'use strict';
// The broker only sees a random-looking group topic and authenticated ciphertext.
// Encrypt each fragment independently so a bad fragment cannot allocate a large transfer.
const enc = new TextEncoder(), dec = new TextDecoder('utf-8',{fatal:true});
const limit = 48 * 1024 * 1024, chunk = 48000, bridgeChunk = 24576;
const hex = bytes => Array.from(new Uint8Array(bytes), b => b.toString(16).padStart(2,'0')).join('');
const digest = s => crypto.subtle.digest('SHA-256',enc.encode(s));
const clients = new Set(), transfers = new Map(), seen = new Map();
const sockets=new Set();
let cache=false, key, topic, device, sending = Promise.resolve(), received = Promise.resolve();
function expire() {
  const now = Date.now();
  for (const [id,t] of transfers) if (now-t.last>90000) transfers.delete(id);
  for (const [id,time] of seen) if (now-time>120000) seen.delete(id);
}
async function accept(packet) {
  if (packet.length<64 || packet.length>chunk+256) return;
  const plain = new Uint8Array(await crypto.subtle.decrypt(
    {name:'AES-GCM',iv:packet.slice(0,12)},key,packet.slice(12)));
  const headerEnd=plain.indexOf(10);
  if(headerEnd<0 || headerEnd>160) return;
  const [from,to,id,index,total]=JSON.parse(dec.decode(plain.slice(0,headerEnd)));
  if(from===device || (to && to!==device) || seen.has(id)) return;
  if(!Number.isInteger(index)||!Number.isInteger(total)||index<0||index>=total||total>Math.ceil(limit/chunk)) return;
  if(!transfers.has(id)) {
    if(transfers.size>=8) transfers.delete(transfers.keys().next().value);
    transfers.set(id,{from,total,parts:new Map(),last:Date.now()});
  }
  const t=transfers.get(id);
  if(t.from!==from || t.total!==total) return;
  t.last=Date.now();
  t.parts.set(index,plain.slice(headerEnd+1));
  if(t.parts.size!==total) return;
  transfers.delete(id); seen.set(id,Date.now());
  const decoder=new TextDecoder('utf-8',{fatal:true});
  const parts=[];
  for(let i=0;i<total;i++) parts.push(decoder.decode(t.parts.get(i),{stream:i+1<total}));
  const text=parts.join('');
  if(text.length>limit || JSON.parse(text).device!==from) return;
  AndroidSync.begin(text.length);
  for(let i=0;i<text.length;i+=bridgeChunk) AndroidSync.append(text.slice(i,i+bridgeChunk));
  AndroidSync.finish();
}
async function start(code,id,relay="",mailbox=false) {
  cache=mailbox;
  device=id;
  topic='matlager/v17/'+hex(await digest('topic/'+code));
  key=await crypto.subtle.importKey('raw',await digest('key/'+code),{name:'AES-GCM'},false,['encrypt','decrypt']);
  setInterval(expire,15000);
  const inbox=topic+'/box/'+hex(await digest(topic+'/'+device))+'/#';
  for(const url of relay ? [relay] : ['wss://broker.emqx.io:8084/mqtt','wss://test.mosquitto.org:8081/mqtt']) {
    // Foreground WebView uses ordinary timers. Its CSP disallows blob workers.
    const client=mqtt.connect(url,{protocolVersion:5,timerVariant:'native',clean:true,reconnectPeriod:4500,connectTimeout:10000,keepalive:30,
      queueQoSZero:false,resubscribe:false,clientId:'ml'+hex(crypto.getRandomValues(new Uint8Array(10)))});
    sockets.add(client);
    client.on('error',()=>{});
    client.on('connect',ack=>{
      client.canKeep=ack.properties?.retainAvailable!==false;
      client.subscribe([topic,inbox],{qos:0},(error,granted)=>{
      if(error || !client.connected || !granted?.length || granted.some(g=>g.qos>=128)) {
        if(client.connected) client.stream.destroy();
        return;
      }
      clients.add(client); AndroidSync.connection(true);
      });
    });
    client.on('close',()=>{clients.delete(client); if(!clients.size) AndroidSync.connection(false);});
    client.on('message',(name,packet)=>{
      if(name===topic || name.startsWith(inbox.slice(0,-1))) received=received.then(()=>accept(packet)).catch(()=>{});
    });
  }
}
function transmit(token) {
  sending=sending.then(async()=>{
    const parts=[];
    for(let offset=0;;offset+=bridgeChunk) {
      const part=AndroidSync.slice(token,offset);
      if(!part.length) break;
      parts.push(part);
    }
    const text=parts.join('');
    if(!text || !clients.size) return;
    const message=JSON.parse(text),to=message.to||'',bytes=enc.encode(text);
    const keep=cache && to && ['join','removed','stock','need','photos','request','ack'].includes(message.lane);
    const lane=message.lane==='removed'?'stock':message.lane;
    const box=keep ? topic+'/box/'+hex(await digest(topic+'/'+to))+'/'+hex(await digest(topic+'/'+device+'/'+lane))+'/' : '';
    if(bytes.length>limit) throw Error('size');
    const id=hex(crypto.getRandomValues(new Uint8Array(16))), total=Math.ceil(bytes.length/chunk);
    for(let i=0;i<total && clients.size;i++) {
      const header=enc.encode(JSON.stringify([device,to,id,i,total])+'\n');
      const part=bytes.subarray(i*chunk,(i+1)*chunk);
      const plain=new Uint8Array(header.length+part.length);plain.set(header);plain.set(part,header.length);
      const iv=crypto.getRandomValues(new Uint8Array(12));
      const cipher=new Uint8Array(await crypto.subtle.encrypt({name:'AES-GCM',iv},key,plain));
      const packet=new Uint8Array(iv.length+cipher.length);packet.set(iv);packet.set(cipher,iv.length);
      for(const client of clients) if(client.connected) {
        if(keep && client.canKeep) {
          // One replaceable slot per sender, destination, message kind and fragment.
          // Expire abandoned fragments even if the next snapshot is smaller.
          client.publish(box+i,packet,{qos:1,retain:true,properties:{messageExpiryInterval:86400}},error=>{
            if(error && client.connected) {
              AndroidSync.problem('Serveren avviste mellomlagring. Prøver direkte.');
              client.publish(topic,packet,{qos:0,retain:false});
            }
          });
        } else client.publish(topic,packet,{qos:0,retain:false});
      }
      if(total>1) await new Promise(resolve=>setTimeout(resolve,45));
    }
  }).catch(()=>AndroidSync.problem('Avbrutt sending. Prøver igjen.')).finally(()=>AndroidSync.release(token));
}
function shutdown() {
  clients.clear();
  for(const client of sockets) client.end(true);
  sockets.clear();
}
AndroidSync.ready();
