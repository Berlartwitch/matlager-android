import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFile} from 'node:fs/promises';
import {randomBytes} from 'node:crypto';
import {setTimeout as sleep} from 'node:timers/promises';
import {chromium} from 'playwright-core';
import {PeerServer} from 'peer';

const live = process.argv.includes('--live');
const files = new URL('../../app/src/main/assets/peer/', import.meta.url);
const listen = server => new Promise(resolve => server.listen(0,'127.0.0.1',resolve));
let peerPort;
if (!live) {
  // Production WebRTC, discovery in a local PeerServer so this check also works offline.
  const app = PeerServer({host:'127.0.0.1',port:0,path:'/signal'}, server => { peerPort=server.address().port; });
  while (!peerPort) await sleep(25);
}
const server=createServer(async (req,res) => {
  const path=req.url.slice(1) || 'index.html';
  if(!['index.html','sharing.js','peerjs.min.js'].includes(path)) {res.writeHead(404).end();return;}
  let body=await readFile(new URL(path,files),'utf8');
  if(!live && path==='peerjs.min.js') {
    body+='\n;globalThis.Peer=class extends globalThis.Peer { constructor(id,options){super(id,{...options,host:"127.0.0.1",port:'+peerPort+',path:"/signal",secure:false,config:{iceServers:[]}});} };';
  }
  if(!live && path==='index.html') body=body.replace('connect-src ','connect-src http://127.0.0.1:* ws://127.0.0.1:* ');
  res.setHeader('Content-Type',path.endsWith('js')?'application/javascript':'text/html');res.end(body);
});
await listen(server);
const browser=await chromium.launch({executablePath:process.env.CHROME_BIN||'/usr/bin/google-chrome',headless:true,args:['--no-sandbox']});
const code=randomBytes(16).toString('hex');
try {
  async function phone(host) {
    const ctx=await browser.newContext(),p=await ctx.newPage();
    await p.addInitScript(({code,host})=>{
      window.received=[];window.sent=new Map();window.connected=false;
      let input='';
      window.AndroidSync={
        ready:()=>window.start(code,host),connection:value=>window.connected=value,
        problem:m=>console.warn(m),begin:()=>input='',append:part=>input+=part,finish:()=>window.received.push(input),
        slice:(token,offset)=>(window.sent.get(token)||'').slice(offset,offset+24576),release:token=>window.sent.delete(token)
      };
      window.put=(token,value)=>{window.sent.set(token,value);window.transmit(token);};
    },{code,host});
    p.on('pageerror',err=>console.error('Browser error',err.message));
    await p.goto('http://127.0.0.1:'+server.address().port);
    return p;
  }
  const [a,b]=await Promise.all([phone(true),phone(false)]);
  const wait={timeout:live?70000:35000};
  await Promise.all([a,b].map(p=>p.waitForFunction(()=>window.connected,null,wait)));
  const payload=JSON.stringify({item:'Blåbær',photo:'abc123'.repeat(35000)});
  await a.evaluate(data=>window.put(1,data),payload);
  await b.waitForFunction(()=>window.received.length===1,null,wait);
  assert.equal(await b.evaluate(()=>window.received[0]),payload);
  await b.evaluate(()=>window.put(2,'bekreftet'));
  await a.waitForFunction(()=>window.received[0]==='bekreftet',null,wait);
  console.log('PASS: encrypted WebRTC transfer and return receipt, '+(live?'public PeerServer':'local PeerServer'));
} finally {
  await browser.close();server.close();
}
process.exit(0);
