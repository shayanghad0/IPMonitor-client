
// Test fixture only. Nothing in tests/ ships in the APK.
const calls=[],now=new Date(),demo={
 setup:true,fa:false,active:false,allowed:true,wire:'up',wireRunning:true,integrated:true,seconds:15,alerts:true,targets:'com.example.app',blocked:'CA,DE',profile:true,kind:'VLESS',ip:'203.0.113.42',session:2538,wireIP:'203.0.113.42 • US',usage:true,
 pool:{selected:'srv0',sources:[],nodes:[],ready:true}
}
const places=['San Francisco','Seattle','Toronto','London','Frankfurt','Tokyo','San Francisco']
const codes=['US','US','CA','GB','DE','JP','US']
const historyData=places.map((city,i)=>{
 const date=new Date()
 date.setDate(now.getDate()-(i>4?1:0))
 date.setHours([8,8,8,7,7,22,18][i],[59,32,15,48,20,10,12][i],0)
 if(i<6)demo.pool.nodes.push({name:city,id:'srv'+i,kind:[1,4].includes(i)?'WireGuard':'VLESS',ms:[24,36,52,89,98,136][i],code:codes[i]})
 return {code:codes[i],city,ip:['203.0.113.42','198.51.100.18','192.0.2.64','203.0.113.86','198.51.100.24','192.0.2.11','203.0.113.42'][i],lat:37.77,lon:-122.42,time:date.getTime()}
})
demo.current=JSON.stringify(historyData[0])
demo.history=JSON.stringify(historyData)
window.demo=demo;window.calls=calls
window.App=new Proxy({
 state:()=>JSON.stringify(demo),apps:()=>JSON.stringify([{name:'Example',id:'com.example.app'},{name:'Browser',id:'org.test.browser'}]),
 configure:(seconds,alerts,map,vpnAlert,blocked)=>Object.assign(demo,{seconds,alerts,map,vpnAlert,blocked,setup:true}),
 targets:(targets,kill,integrated)=>Object.assign(demo,{targets,kill,integrated}),
 language:fa=>demo.fa=fa,clear:()=>demo.history='[]',
 useServer:id=>demo.pool.selected=id
},{get:(target,key)=>target[key]||((...args)=>calls.push([key,...args]))})

