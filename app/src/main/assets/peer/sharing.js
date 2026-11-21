/* Two fixed roles discover each other through PeerServer. The pairing secret stays on-device. */
'use strict';
const enc = new TextEncoder(), dec = new TextDecoder('utf-8', {fatal:true});
const wireLimit = 52 * 1024 * 1024;
const sliceSize = 24576;
let peer, channel, sendingKey, receivingKey, remoteId, isHost, ownId, connectingSince = 0;
let receiving = Promise.resolve(), sending = Promise.resolve();
const hex = bytes => Array.from(new Uint8Array(bytes), b => b.toString(16).padStart(2,'0')).join('');
async function derive(code, purpose) {
  return crypto.subtle.digest('SHA-256', enc.encode('matlager-webrtc-v1/' + purpose + '/' + code));
}
async function cipherKey(code, role) {
  return crypto.subtle.importKey('raw', await derive(code, role + '/key'), {name:'AES-GCM'}, false, ['encrypt','decrypt']);
}
function clearConnection(c) {
  if (c !== channel) return;
  channel = undefined; connectingSince = 0;
  AndroidSync.connection(false);
}
function bind(c) {
  if (c.peer !== remoteId || (channel && channel !== c)) { c.close(); return; }
  channel = c;
  connectingSince = Date.now();
  c.on('open', () => { if (channel === c) AndroidSync.connection(true); });
  c.on('close', () => clearConnection(c));
  c.on('error', () => { clearConnection(c); c.close(); });
  c.on('data', raw => {
    receiving = receiving.then(async () => {
      if (channel !== c || !(raw instanceof ArrayBuffer || ArrayBuffer.isView(raw))) return;
      const bytes = raw instanceof ArrayBuffer ? new Uint8Array(raw) : new Uint8Array(raw.buffer,raw.byteOffset,raw.byteLength);
      if (bytes.length < 28 || bytes.length > wireLimit) throw Error('size');
      const clear = await crypto.subtle.decrypt({name:'AES-GCM',iv:bytes.subarray(0,12)}, receivingKey, bytes.subarray(12));
      if (channel !== c) return;
      const text = dec.decode(clear);
      AndroidSync.begin(text.length);
      for (let i=0;i<text.length;i+=sliceSize) AndroidSync.append(text.slice(i,i+sliceSize));
      AndroidSync.finish();
    }).catch(() => { clearConnection(c); c.close(); });
  });
}
function tick() {
  if (!peer || peer.destroyed) {
    peer = new Peer(ownId,{secure:true,debug:0});
    peer.on('connection', c => { if (isHost) bind(c); else c.close(); });
    peer.on('error', () => { if (channel && !channel.open) { const c=channel; clearConnection(c); c.close(); } });
    return;
  }
  if (peer.disconnected) { try { peer.reconnect(); } catch (_) {} }
  if (channel && !channel.open && Date.now()-connectingSince > 20000) {
    const old=channel; clearConnection(old); old.close();
  }
  if (!isHost && peer.open && !channel) bind(peer.connect(remoteId,{reliable:true,serialization:'binary'}));
}
async function start(code, host) {
  isHost = host;
  const me=host?'owner':'member', them=host?'member':'owner';
  ownId = 'ml14-' + hex(await derive(code,me+'/id')).slice(0,40);
  remoteId = 'ml14-' + hex(await derive(code,them+'/id')).slice(0,40);
  sendingKey=await cipherKey(code,me); receivingKey=await cipherKey(code,them);
  tick(); setInterval(tick,5000);
}
function transmit(token) {
  sending=sending.then(async () => {
    const c=channel;
    if (!c || !c.open) return;
    let parts=[], part;
    for(let offset=0;(part=AndroidSync.slice(token,offset)).length;offset+=sliceSize) parts.push(part);
    if (!parts.length) return;
    const iv=crypto.getRandomValues(new Uint8Array(12));
    const clear=enc.encode(parts.join(''));
    if(clear.length+28>wireLimit) { AndroidSync.problem("Oppdateringen er for stor."); return; }
    const encrypted = new Uint8Array(await crypto.subtle.encrypt({name:'AES-GCM',iv},sendingKey,clear));
    const out=new Uint8Array(iv.length+encrypted.length); out.set(iv); out.set(encrypted,iv.length);
    if (channel===c && c.open) c.send(out.buffer);
  }).catch(() => AndroidSync.problem("Avbrutt sending. Prøver igjen.")).finally(() => AndroidSync.release(token));
}
AndroidSync.ready();
