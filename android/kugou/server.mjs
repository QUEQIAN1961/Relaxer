// Relaxer product gateway for the registered Kugou OpenAPI. The APK never contains PKEY.
import {createServer} from 'node:http'
import {createHash, randomUUID} from 'node:crypto'
import {isIP} from 'node:net'
import {pathToFileURL} from 'node:url'

const routes = {
  '/qr': ['user/qrcode/get', []],
  '/poll': ['user/qrcode/auth', ['ticket']],
  '/profile': ['vip/client/ssov2/userinfo', []],
  '/self': ['favorite/selfv2/list', ['page']],
  '/other': ['favorite/otherv2/list', ['page']],
  '/tracks': ['favorite/song', ['playlist_id','type','page']],
  '/daily': ['awesome/everyday', []],
  '/featured': ['playlist/awesome', ['page']],
  '/list': ['playlist/song', ['playlist_id','page']]
}
const valid = s => typeof s === 'string' && s.length > 0 && s.length <= 8192
export function gateway({pid,pkey,send=fetch}) {
  if (!valid(pid) || !valid(pkey)) throw new Error('Missing registered Kugou PID/PKEY')
  return createServer(async (req,res)=>{
    res.setHeader('Content-Type','application/json')
    res.setHeader('Cache-Control','no-store')
    const fail=code=>{res.statusCode=code; res.end('{}')}
    const path=req.url
    if(req.method!=='POST'||!Object.hasOwn(routes,path)) return fail(404)
    // The listener is loopback-only. The TLS reverse proxy must overwrite X-Real-IP.
    const ip=req.headers['x-real-ip']
    if(!isIP(ip)) return fail(400)
    let payload=''
    try{
      req.setEncoding('utf8')
      for await(const chunk of req){
        payload+=chunk
        if(payload.length>24000) return fail(413)
      }
      const input=JSON.parse(payload)
      if(!input || !valid(input.device_id) || input.device_id.length>64) return fail(400)
      const guest=path==='/qr'||path==='/poll'
      if(!guest && (!valid(input.userid)||!valid(input.token))) return fail(400)
      const body={pid,sp:'KG',device_id:input.device_id,client_ip:ip,
        timestamp:Math.floor(Date.now()/1000),nonce:randomUUID(),ssl:1,
        userid:guest?'anonymous':input.userid,token:guest?'password':input.token}
      if(guest) body.refresh=0
      if(path==='/profile') body.extend=2
      const [api,fields]=routes[path]
      for(const field of fields){
        const value=input[field]
        if(field==='page'){
          if(!Number.isSafeInteger(value)||value<1) return fail(400)
          body.size=path==='/featured'?10:30
        }else if(!valid(value) || (field==='type' && !['self','other'].includes(value))) return fail(400)
        body[field]=value
      }
      const data=JSON.stringify(body)
      const signature=createHash('md5').update(data).update(pkey).digest('hex')
      const reply=await send('https://thirdsso.kugou.com/v2/'+api,{
        method:'POST',body:data,redirect:'error',signal:AbortSignal.timeout(10000),
        headers:{'Content-Type':'application/json',signature}})
      if(!reply.ok) return fail(502)
      const result=await reply.json()
      if(!Number.isInteger(result.error_code)) return fail(502)
      res.end(JSON.stringify({error_code:result.error_code,data:result.data}))
    }catch(e){fail(e instanceof SyntaxError?400:502)}
  })
}
if(process.argv[1] && import.meta.url===pathToFileURL(process.argv[1]).href){
  gateway({pid:process.env.KUGOU_PID,pkey:process.env.KUGOU_PKEY}).listen(8096,'127.0.0.1')
}
