import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFile} from 'node:fs/promises';
import {randomBytes,randomUUID} from 'node:crypto';
import {chromium} from 'playwright-core';
const files=new URL('../../app/src/main/assets/peer/',import.meta.url);
const server=createServer(async(req,res)=>{
  const path=req.url.slice(1)||'index.html';
  if(!['index.html','sharing.js','mqtt.min.js'].includes(path)) {res.writeHead(404).end();return;}
  res.setHeader('Content-Type',path.endsWith('js')?'application/javascript':'text/html');
  res.end(await readFile(new URL(path,files)));
});
await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
const browser=await chromium.launch({executablePath:'/usr/bin/google-chrome',headless:true});
const code=process.env.TEST_ROOM || randomBytes(16).toString('hex');
try {
  async function phone(identity=randomUUID()) {
    const ctx=await browser.newContext({ignoreHTTPSErrors:process.env.TEST_RELAY==='wss://localhost/local-ci/mqtt'}),p=await ctx.newPage();
    p.on('pageerror',err=>console.error(err.message));
    p.on('console',m=>{if(m.type()==='error') console.log(m.text().split('?')[0].slice(0,130));});
    await p.addInitScript(({code,id,relay})=>{
      window.workerBlocked=false;
      document.addEventListener('securitypolicyviolation',e=>{
        if(e.effectiveDirective==='worker-src') window.workerBlocked=true;
      });
      window.id=id;window.messages=[];window.sent=new Map();let text='';
      window.AndroidSync={ready:()=>window.start(code,id,relay,true),connection:v=>window.up=v,problem:m=>console.error(m),
        begin:()=>text='',append:s=>text+=s,finish:()=>window.messages.push(JSON.parse(text)),
        slice:(t,i)=>(window.sent.get(t)||'').slice(i,i+24576),release:t=>window.sent.delete(t)};
      window.send=(t,to)=>{window.sent.set(t,JSON.stringify({device:id,to,test:'Blåbær'.repeat(18000)}));window.transmit(t);};
    },{code,id:identity,relay:process.env.TEST_RELAY});
    await p.goto('http://127.0.0.1:'+server.address().port);
    await p.waitForFunction(()=>window.up,null,{timeout:60000});
    assert.equal(await p.evaluate(()=>window.workerBlocked),false,'MQTT must work without a blob worker');
    return p;
  }
  if (process.env.REMOTE_PHONE) {
    const p=await phone();
    const deadline=Date.now()+150000;
    let complete=false;
    for(let i=1;Date.now()<deadline;i++) {
      await p.evaluate(i=>window.send(i,''),i);
      await new Promise(resolve=>setTimeout(resolve,3000));
      const count=await p.evaluate(()=>new Set(window.messages.filter(m=>m.test==='Blåbær'.repeat(18000)).map(m=>m.device)).size);
      if(count>=2) {
        for(let n=0;n<3;n++) {
          await p.evaluate(i=>window.send(i,''),i+100+n);
          await new Promise(resolve=>setTimeout(resolve,2000));
        }
        complete=true;
        break;
      }
    }
    assert.ok(complete,'Expected encrypted messages from two other runners');
    console.log('PASS: received messages from both other machines through the public relay');
  } else {
  const [a,b,c]=await Promise.all([phone(),phone(),phone()]);
  await a.evaluate(()=>window.send(1,''));
  for(const p of [b,c]) await p.waitForFunction(()=>window.messages[0]?.test==='Blåbær'.repeat(18000),null,{timeout:45000});
  // No overlap between the publishing and receiving browser for this address.
  const lateId=randomUUID();
  await a.evaluate(to=>{
    window.sent.set(91,JSON.stringify({device:window.id,to,lane:'stock',test:'forsinket'.repeat(12000)}));
    window.transmit(91);
  },lateId);
  await a.waitForFunction(()=>!window.sent.has(91));
  await new Promise(resolve=>setTimeout(resolve,2500));
  await a.close();
  const late=await phone(lateId);
  await late.waitForFunction(()=>window.messages.some(m=>m.test==='forsinket'.repeat(12000)),null,{timeout:35000});
  console.log('PASS: encrypted multi-part delivery after sender disconnects');
  await late.close();
  await b.evaluate(id=>window.send(2,id),await c.evaluate(()=>window.id));
  await c.waitForFunction(()=>window.messages.length===2,null,{timeout:45000});
  assert.equal(await c.evaluate(()=>window.messages[1].device),await b.evaluate(()=>window.id));
  console.log('PASS: three clients, encrypted multi-part delivery and transport between two remaining sockets (membership is tested on Android)');
  }
} finally {await browser.close();server.close();}
