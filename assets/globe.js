
// Orthographic map. Project the requested lat/lon onto the focal point.
// Cache the artwork between state polls. Animation is limited to the pin.
const earthRenderer=(()=>{
 const tau=Math.PI*2, deg=tau/360, W=940,H=730
 let mask
 const makeCanvas=(w,h)=>{
  if(typeof document==='undefined')return new OffscreenCanvas(w,h)
  const c=document.createElement('canvas');c.width=w;c.height=h;return c
 }
 function raster(){
  const m=makeCanvas(2880,1440)
  const p=m.getContext('2d',{willReadFrequently:true})
  p.beginPath()
  for(const path of coast){
   p.moveTo(1440+.8*path[0],720-.8*path[1])
   for(let i=2;i<path.length;i+=2)p.lineTo(1440+.8*path[i],720-.8*path[i+1])
   p.closePath()
  }
  p.fill('evenodd')
  const rgba=p.getImageData(0,0,m.width,m.height).data,land=new Uint8Array(rgba.length/4)
  for(let i=0;i<land.length;i++)land[i]=rgba[4*i+3]
  m.width=m.height=1
  return land
 }
 function paint(lat,lon,rtl){
  const land=mask||(mask=raster()),c=makeCanvas(W,H)
  const ctx=c.getContext('2d'),img=ctx.createImageData(W,H),pix=img.data
  let seed=76241
  const rand=()=>((seed=Math.imul(seed,1664525)+1013904223>>>0)/4294967296)
  const pinX=rtl?.525:.55,pinY=.422
  const R=rtl?1.02:.907,top=.075
  const dx=Math.min(rtl?.128:.163,Math.cos(lat*deg)*.75)*(rtl?1:-1)
  const cx=pinX-dx*R,cy=top+R,dy=(cy-pinY)/R
  const delta=Math.asin(dx/Math.max(1e-7,Math.cos(lat*deg)))
  const lat0=Math.atan2(Math.sin(lat*deg),Math.cos(lat*deg)*Math.cos(delta))-Math.atan2(dy,Math.sqrt(Math.max(0,1-dx*dx-dy*dy)))
  const lon0=lon*deg-delta,cc=Math.cos(lat0),ss=Math.sin(lat0)
  const sparks=[]
  for(let j=0;j<H;j++){
   const Y=(cy-j/W)/R
   for(let i=0;i<W;i++){
    const X=(i/W-cx)/R,r=Math.sqrt(X*X+Y*Y),h=(1-r)*R
    if(h<-.071)continue
    let a=0,b=0,d=0
    const haze=89*Math.exp(-Math.abs(h)*(h<0?51:31))+99*Math.exp(-Math.abs(h)*133)
    if(h>=0){
     const Z=Math.sqrt(1-r*r)
     const phi=Math.asin(Math.max(-1,Math.min(1,ss*Z+cc*Y)))/deg
     const lam=(lon0+Math.atan2(X,cc*Z-ss*Y))/deg
     const k=Math.min(1439,(90-phi)*8|0)*2880+((lam+900)%360*8|0)
     const ground=land[k]/255
     const shore=ground>.1&&(land[k-1]<100||land[k+1]<100||land[k+2880]<100||land[k-2880]<100)
     const grain=rand()
     const line=Math.min(Math.abs((lam+1085)%10-5)*Math.cos(phi*deg),Math.abs((phi+95)%10-5)*Math.max(.14,Z))
     const grid=Math.max(0,1-line/.143)*(ground?8:17)
     const glow=ground*((12+36*grain**4)*(1.02-.47*Z)+13*grain)
     const intensity=(shore?42+grain*110:0)+glow+grid
     a=0;b=15+intensity;d=19+intensity*.73
     if(ground&&rand()<(shore?.21:.041)*(1.3-Math.abs(phi)/80))sparks.push([i,j,rand(),shore,phi])
    }else{a=3;b=12;d=20}
    const edge=212*Math.exp(-Math.abs(h)*319),off=(j*W+i)*4
    pix[off]=a+edge+haze*.1;pix[off+1]=b+edge+haze;pix[off+2]=d+edge+haze*.9;pix[off+3]=255
   }
  }
  ctx.putImageData(img,0,0)
  ctx.globalCompositeOperation='lighter'
  function glow(x,y,r,alpha){
   const g=ctx.createRadialGradient(x,y,0,x,y,r)
   g.addColorStop(0,`rgba(140,255,225,${alpha})`);g.addColorStop(.15,`rgba(8,255,137,${alpha*.56})`);g.addColorStop(1,'rgba(0,244,149,0)')
   ctx.fillStyle=g;ctx.fillRect(x-r,y-r,2*r,2*r)
  }
  function dot(x,y,r,a){
   ctx.fillStyle=`rgba(97,255,163,${a})`;ctx.beginPath();ctx.arc(x,y,r,0,tau);ctx.fill()
  }
  for(const [x,y,t,coast,latitude] of sparks){
   const f=t**4*(Math.abs(latitude)>52?.68:1)
   dot(x,y,.47+f*1.13,.14+.72*t)
   if(t>.98||coast&&t>.71)glow(x,y,1+5*f,.12+.31*f)
  }
  for(const [l,p,rank] of lights){
   const sl=Math.sin(p*.01*deg),cl=Math.cos(p*.01*deg),dl=l*.01*deg-lon0
   if(ss*sl+cc*cl*Math.cos(dl)<0)continue
   const x=(cx+cl*Math.sin(dl)*R)*W,y=(cy-(cc*sl-ss*cl*Math.cos(dl))*R)*W
   if(x<0||x>W||y<0||y>H)continue
   const size=Math.max(.6,(rank-5)/3)
   glow(x,y,5+size*7,.24);glow(x,y,3.8+size,.71);dot(x,y,size*.89,.93)
   for(let j=0;j<size*14;j++){const v=rand()*tau,r=rand()**2*size*11;dot(x+Math.cos(v)*r,y+Math.sin(v)*r*.8,rand()+.14,rand()*.64)}
  }
  // Translucent network arcs, terminating at the exit marker.
  const X=pinX*W,Y=pinY*W
  for(const [from,controlX,controlY] of (rtl?[[.29,.21,.08],[.43,.2,.24],[.61,.27,.39]]:[[.32,.19,.135],[.56,.23,.21],[.665,.18,.41]])){
   const F=from*W,U=W*controlX,V=W*controlY
   const g=ctx.createLinearGradient(0,0,X,Y)
   g.addColorStop(0,'rgba(5,150,129,.08)');g.addColorStop(.6,'rgba(54,237,184,.48)');g.addColorStop(1,'rgba(26,252,159,.14)')
   ctx.strokeStyle=g;ctx.lineWidth=1.68;ctx.beginPath();ctx.moveTo(-20,F);ctx.quadraticCurveTo(U,V,X,Y);ctx.stroke()
   for(let j=0;j<3;j++){
    const t=.1+.68*rand(),q=1-t,x=-20*q*q+2*q*t*U+t*t*X,y=F*q*q+2*q*t*V+t*t*Y
    if((x/W-cx)**2+(y/W-cy)**2>R*R+.015)continue
    glow(x,y,8,.35);dot(x,y,1.2,.79)
   }
  }
  return c
 }
 return paint
})()

// Keep the first map render off the UI thread when the WebView supports it.
// Older WebViews fall back to the exact same projection on a canvas.
if(typeof document==='undefined'){
 importScripts('earth.js')
 self.onmessage=({data})=>{
  const result=earthRenderer(...data.args).transferToImageBitmap()
  self.postMessage({id:data.id,result},[result])
 }
}
const drawEarth=(()=>{
 let cache,key,worker,task=0,pending=null,fallback=false,timeout
 function display(canvas,art){
  canvas.width=art.width;canvas.height=art.height
  canvas.getContext('2d').drawImage(art,0,0)
 }
 function finish(id,art){
  if(!pending||pending.id!==id){if(art.close)art.close();return}
  clearTimeout(timeout)
  if(cache&&cache.close)cache.close()
  key=pending.key;cache=art
  if(pending.canvas.isConnected)display(pending.canvas,cache)
  pending=null
 }
 function local(){
  if(worker)worker.terminate()
  worker=null;fallback=true
  if(pending)finish(pending.id,earthRenderer(...pending.args))
 }
 return function(canvas,lat,lon,rtl){
  if(!canvas)return
  const hash=[Math.round(lat*100),Math.round(lon*100),rtl].join('|')
  if(key===hash){display(canvas,cache);return}
  if(pending&&pending.key===hash){pending.canvas=canvas;return}
  pending={id:++task,canvas,key:hash,args:[lat,lon,rtl]}
  if(fallback||typeof OffscreenCanvas==='undefined'||location.protocol!=='https:')return local()
  try{
   if(!worker){
    worker=new Worker('globe.js')
    worker.onmessage=({data})=>finish(data.id,data.result)
    worker.onerror=e=>{e.preventDefault();local()}
   }
   clearTimeout(timeout);timeout=setTimeout(local,4500)
   worker.postMessage({args:pending.args,id:task})
  }catch(_){local()}
 }
})()
