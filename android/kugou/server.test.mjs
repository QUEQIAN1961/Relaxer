import {test} from 'node:test'
import assert from 'node:assert/strict'
import {createHash} from 'node:crypto'
import {once} from 'node:events'
import {gateway} from './server.mjs'

test('registered gateway requires configuration',()=>{
  assert.throws(()=>gateway({}),/PID/)
})

test('OpenAPI routing and signed JSON use the same bytes',async t=>{
  const calls=[]
  const send=async (url,options)=>{
    assert.equal(options.redirect,'error')
    assert.equal(options.headers.signature,createHash('md5').update(options.body+'test-key').digest('hex'))
    calls.push([url,JSON.parse(options.body)])
    return Response.json({error_code:200301})
  }
  const server=gateway({pid:'fixture',pkey:'test-key',send})
  server.listen(0,'127.0.0.1')
  await once(server,'listening')
  t.after(()=>server.close())
  const post=(path,args)=>fetch('http://127.0.0.1:'+server.address().port+path,{
    method:'POST',headers:{'x-real-ip':'192.0.2.1'},
    body:JSON.stringify({device_id:'dev',pid:'ignored',client_ip:'ignored',...args})})
  assert.equal((await post('/tracks',{})).status,400)
  assert.equal((await post('/unknown',{})).status,404)
  assert.equal((await post('/poll',{})).status,400)
  const user={userid:'101',token:'test-value'}
  for(const path of ['/qr','/poll','/profile','/self','/other','/tracks','/daily','/featured','/list']){
    const r=await post(path,{...user,type:'self',playlist_id:'我的歌单',ticket:'sample',page:1})
    assert.equal((await r.json()).error_code,200301)
    const [url,body]=calls.at(-1)
    assert.ok(url.startsWith('https://thirdsso.kugou.com/v2/'))
    assert.equal(body.client_ip,'192.0.2.1')
    assert.equal(body.pid,'fixture')
    assert.equal(body.sp,'KG')
    assert.equal(body.userid,path==='/qr'||path==='/poll'?'anonymous':'101')
    assert.equal(body.ticket,path==='/poll'?'sample':undefined)
    if(path==='/tracks') assert.equal(body.playlist_id,'我的歌单')
  }
  assert.equal(calls.length,9)
  assert.equal(new Set(calls.map(c=>c[1].nonce)).size,9)
})
