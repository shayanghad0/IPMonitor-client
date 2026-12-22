
'use strict'
const $=id=>document.getElementById(id)
const esc=x=>String(x==null?'':x).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]))
const read=(value,fallback)=>{try{return JSON.parse(value)||fallback}catch(_){return fallback}}
const list=str=>(str||'').split(',').filter(Boolean)
const state=()=>{
 try{return read(App.state(),{})}
 catch(error){return {}}
}
let s=state(),fa=!!s.fa,tab='home',setup=s.setup?0:1,modal='',subject='',query='',sortBy='speed',timer
const loadDraft=()=>({mode:s.integrated?'vpn':s.kill?'root':s.setup?'monitor':'vpn',apps:list(s.targets),countries:list(s.blocked),seconds:s.seconds||60,alerts:s.alerts!==false,vpnAlert:s.vpnAlert!==false,map:s.map!==false})
let draft=loadDraft()
let chosen=new Set(),available=[],sheetQuery=''
const tr=(en,faText)=>fa?faText:en
const num=v=>fa?String(v).replace(/[0-9]/g,k=>'۰۱۲۳۴۵۶۷۸۹'[+k]):String(v)
const pad=n=>String(n).padStart(2,'0')
const normalize=text=>String(text).trim().toLowerCase().replace(/ي/g,'ی').replace(/ك/g,'ک').replace(/[‌\s]/g,'')
const pool=()=>s.pool||{nodes:[],sources:[],selected:'',ready:false}
const selected=()=>pool().nodes.find(e=>e.id===pool().selected)
const locks=()=>Object.keys(s).filter(k=>k.startsWith('lock_'))
const wire=()=>s.integrated||s.wireRunning
const online=()=>wire()?s.wire==='up':s.active&&!s.error&&s.current&&s.sampled!==false
const mode=()=>setup?draft.mode:wire()?'vpn':s.kill?'root':'monitor'
const menus=()=>({home:tr('Home','خانه'),servers:tr('Servers','سرورها'),history:tr('History','تاریخچه'),settings:tr('Settings','تنظیمات')})
// The first screen needs no IP coordinates. Leave the live projection
// and animated pin for a verified location instead of blocking the first paint.
const defaultGlobe=()=>`<img class="defaultGlobe" alt="" aria-hidden="true" src="globe-${fa?'rtl':'ltr'}.webp">`
const brand=()=>`<div class="brand">${icon('target')}<span>${tr('IP Monitor','پایش آی‌پی')}</span></div>`
const disabled=x=>x?' disabled':''
const attrs=(action,value='')=>`data-do="${esc(action)}" data-value="${esc(value)}"`
const btn=(action,body,cls='',value='',extra='')=>`<button class="${cls}" ${attrs(action,value)} ${extra}>${body}</button>`
const labeled=(action,glyph,label,cls='edge',value='')=>btn(action,icon(glyph),cls,value,`aria-label="${esc(label)}"`)
const header=(title,action='')=>`<header><h1>${esc(title)}</h1>${action}</header>`
const toggle=on=>`<span aria-hidden="true" class="switch ${on?'enabled':''}"></span>`
const done=()=>`<span class="done">${icon('check')}</span>`
const hint=(text,warning=false)=>`<p class="hint ${warning?'caution':''}">${esc(text)}</p>`
const empty=(glyph,title,description)=>`<div class="emptyState">${icon(glyph)}<b>${esc(title)}</b><span>${esc(description)}</span></div>`
const group=items=>`<div class="card group">${items}</div>`
function row(glyph,label,action,value='',end='next',arg='',extra=''){
 const switchRow=typeof end==='boolean'
 const tail=switchRow?toggle(end):`<span class="end">${esc(value)}${end==='done'?done():end?icon(end):''}</span>`
 return btn(action,(glyph?icon(glyph):'')+`<span class="label">${esc(label)}</span>`+tail,'row '+extra,arg,switchRow?`role="switch" aria-checked="${end}"`:'')
}
const regionIndex=new Map(regions.map(r=>[r[0],r]))
function country(code,fallback=''){
 const r=regionIndex.get(code)
 return r?r[fa?2:1]:fallback
}
const city=name=>fa&&Object.prototype.hasOwnProperty.call(towns,name)?towns[name]:name
const flag=code=>`<span class="flag">${regionIndex.has(code)?`<img alt="" src="flags/${code.toLowerCase()}.svg" loading="lazy">`:icon('globe')}</span>`
const appCount=n=>num(n)+tr(n===1?' app':' apps',' برنامه')
const countryCount=n=>num(n)+tr(' selected',' کشور')
const interval=n=>num(n>=60&&n%60===0?n/60:n)+(n>=60&&n%60===0?tr(n===60?' minute':' minutes',' دقیقه'):tr(' seconds',' ثانیه'))
const search=(id,placeholder,value='')=>`<label class="search">${icon('search')}<input type="search" autocapitalize="off" autocomplete="off" spellcheck="false" id="${id}" value="${esc(value)}" placeholder="${esc(placeholder)}" aria-label="${esc(placeholder)}"></label>`
const locationRow=()=>read(s.current,{})
function showToast(message){
 $('toast').textContent=message;$('toast').hidden=false
 clearTimeout(timer);timer=setTimeout(()=>$('toast').hidden=true,2900)
}
function configure(fields={}){
 const c=Object.assign({seconds:s.seconds||60,alerts:s.alerts!==false,map:s.map!==false,vpnAlert:s.vpnAlert!==false,blocked:s.blocked||''},fields)
 App.configure(c.seconds,c.alerts,c.map,c.vpnAlert,c.blocked)
}
function paintTabs(){
 $('tabs').hidden=!!setup
 $('tabs').innerHTML=setup?'':Object.entries(menus()).map(([id,label])=>btn('tab',`${icon(id)}<span>${label}</span>`,tab===id?'on':'',id,tab===id?'aria-current="page"':'')).join('')
}
function latency(ms){
 const color=ms<0?'unknown':ms<120?'':ms<240?'average':'slow'
 const display=ms===-2?'…':ms===-3?tr('Failed','ناموفق'):ms>=0?num(ms)+' ms':'—'
 return `<span class="latency"><span class="signal ${color}" aria-hidden="true"><i></i><i></i><i></i><i></i></span><bdi dir="ltr">${display}</bdi></span>`
}
function profileInfo(e){
 const raw=String(e.name),emoji=raw.match(/[\u{1f1e6}-\u{1f1ff}]{2}/u)
 const cleaned=raw.replace(/[\u{1f1e6}-\u{1f1ff}]{2}/gu,'').trim()
 const known=e.id===pool().selected&&s.wire==='up'?locationRow().code:e.code
 const code=known||(emoji?Array.from(emoji[0],c=>String.fromCharCode(c.codePointAt(0)-127397)).join(''):'')
 return {name:city(cleaned||raw),code}
}
function serverCard(){
 const e=selected()
 if(!e)return btn('servers',flag('')+`<span class="identity"><b>${tr('Choose a server','انتخاب سرور')}</b><small>${tr('Subscription, links or file','اشتراک، لینک یا فایل')}</small></span>`+icon('next'),'card serverCard')
 const info=profileInfo(e),label=[country(info.code),e.kind].filter(Boolean).join(' · ')
 return btn('servers',flag(info.code)+`<span class="identity"><b class="ell" dir="auto">${esc(info.name)}</b><small class="ell">${esc(label)}</small></span>`+latency(e.ms)+icon('next'),'card serverCard')
}
function protectionRows(){
 return row('bolt',tr('Kill switch','قطع اضطراری'),'switch','',!!(wire()||s.kill))+
        row('apps',tr('Protected apps','برنامه‌های محافظت‌شده'),'apps',appCount(list(s.targets).length))
}
function timeText(){
 const sec=s.session||0
 return num([Math.floor(sec/3600),Math.floor(sec/60)%60,sec%60].map(pad).join(':'))
}
function connection(){
 const vpn=wire(),on=online()
 const paused=['failure','restricted','missing'].includes(s.wire)
 let title,detail='',type='shield',tone='mint',action
 if(vpn){
  title=({
   starting:tr('Connecting','در حال اتصال'),checking:tr('Verifying IP','بررسی آی‌پی'),stopping:tr('Disconnecting','در حال قطع اتصال'),
   up:tr('Connected','متصل'),failed:tr('Not protected','بدون محافظت'),revoked:tr('VPN revoked','لغو مجوز VPN')
  })[s.wire]||(paused?tr('Traffic paused','ترافیک متوقف شد'):tr('Disconnected','قطع شده'))
  if(on){type='secure';detail=timeText()}
  else if(paused||s.wire==='failed'||s.wire==='revoked'){
   tone='yellow';type='warn'
   detail=s.wire==='restricted'?tr('Restricted country','کشور غیرمجاز')+' · '+s.wireIP:
    s.wire==='missing'?tr('Import a profile to retry.','برای تلاش دوباره، کانفیگ وارد کنید.'):
    s.wire==='failure'?tr('VPN or IP check failed.','بررسی VPN یا آی‌پی ناموفق بود.'):
    tr('Direct internet may be available.','اینترنت مستقیم ممکن است در دسترس باشد.')
  }else if(!s.wireRunning)detail=tr('Selected apps may use direct internet.','برنامه‌های منتخب ممکن است به اینترنت مستقیم دسترسی داشته باشند.')
  else detail=tr('Checking the selected route…','در حال بررسی مسیر انتخابی…')
  action=s.wire==='stopping'?title:s.wireRunning?tr('Disconnect','قطع اتصال'):tr('Connect','اتصال')
 }else{
  type='target'
  title=s.active?tr('Monitoring','در حال پایش'):tr('Monitoring off','پایش غیرفعال')
  detail=s.active?(s.error?tr('IP check failed · Retrying','خطای بررسی آی‌پی · تلاش مجدد'):s.vpn?tr('External VPN detected','VPN خارجی شناسایی شد'):tr('No VPN detected','VPN شناسایی نشد')):tr('IP monitoring only','فقط پایش آی‌پی')
  action=s.active?tr('Stop monitoring','توقف پایش'):tr('Start monitoring','شروع پایش')
  if(s.error||s.lost)tone='yellow'
 }
 const ip=on?s.ip:'',o=locationRow()
 const hasPin=!!(on&&s.map!==false&&o.lat!=null&&o.lon!=null&&o.lat!==''&&o.lon!==''&&Math.abs(+o.lat)<=90&&Math.abs(+o.lon)<=180)
 const place=hasPin?city(o.city)||country(o.code,o.country):''
 const notify=!s.allowed||s.wireMuted||s.warningDisabled
 return `<div class="homeView"><header>${brand()}${labeled('notifications','bell',tr('Notifications','اعلان‌ها'),'edge bellBtn'+(notify?' off':''))}</header>
  <div class="hero"><div class="planet">${hasPin?`<canvas id="earth" aria-hidden="true" data-lat="${+o.lat}" data-lon="${+o.lon}"></canvas>`:defaultGlobe()}
   ${hasPin?`<span class="pin"></span><span class="place ell" dir="auto">${esc(place)}</span>`:''}
  </div></div>
  <div class="summary"><div class="status ${title.length>13?'long':''}">${icon(type,tone)}<span>${esc(title)}</span></div>
  <div id="elapsed" class="${vpn&&on?'':'note'}" dir="${vpn&&on?'ltr':'auto'}">${esc(detail)}</div>
  ${ip?btn('copy',`<bdi dir="ltr">${esc(ip)}</bdi>${icon('copy')}`,'ip'+(ip.length>17?' v6':''),'',`aria-label="${tr('Copy IP','کپی آی‌پی')} ${esc(ip)}"`):`<div class="ip empty">${tr('IP unavailable','آی‌پی در دسترس نیست')}</div>`}
  ${vpn&&s.wireRunning&&(paused||s.wire==='failed')?btn('retry',icon('refresh')+tr('Reconnect','اتصال مجدد'),'retry'):''}
  ${btn('power',icon('power')+'<span>'+action+'</span>','primary','',`id="mainAction"${disabled(s.wire==='stopping')}`)}
  ${serverCard()}
  <div class="quick">${protectionRows()}</div>
  ${locks().length?btn('restore',tr('Restore blocked apps','رفع محدودیت برنامه‌ها'),'popLink yellow'):''}
  ${s.noTLS&&vpn?hint(tr('This profile has no TLS or REALITY.','این کانفیگ TLS یا REALITY ندارد.'),true):''}
  ${notify&&s.wireRunning?btn('permissions',tr('Enable VPN notifications for Disconnect','برای قطع از اعلان، اعلان VPN را فعال کنید'),'popLink yellow'):''}
  </div></div>`
}


const importTiles=()=>`<div class="tiles">${[['link','sub',tr('Subscription','اشتراک')],['paste','paste',tr('Paste links','چسباندن لینک')],['file','file',tr('File','فایل')]].map(([glyph,act,title])=>btn(act,icon(glyph)+`<span>${title}</span>`)).join('')}</div>`
const sorts=()=>({speed:tr('Fastest first','سریع‌ترین'),name:tr('By name','نام سرور'),added:tr('Added order','ترتیب افزودن')})
function servers(){
 return `<div class="page">${header(menus().servers,labeled('add','add',tr('Add server','افزودن سرور')))}
 ${search('serverSearch',tr('Search servers','جستجوی سرور'),query)}
 ${importTiles()}<div id="networkBody">${network()}</div></div>`
}
function network(){
 const p=pool(),testing=p.nodes.some(n=>n.ms===-2),testable=p.nodes.some(n=>n.kind!=='WireGuard')
 const sources=p.sources.length?btn('feeds',icon('link')+tr('Manage subscriptions','مدیریت اشتراک‌ها')+' · '+num(p.sources.length),'popLink'):''
 const controls=`<div class="controls">
 ${btn('sort',sorts()[sortBy]+icon('down'),'control')}
 ${btn(testing?'cancelPing':'ping',icon('pulse')+ (testing?tr('Stop','توقف'):tr('Ping all','پینگ همه')),'control mint','',''+disabled(!testable))}
 </div>`
 if(p.storageError)return empty('warn',tr('Cannot read saved servers','خواندن سرورها ناموفق بود'),tr('Unlock the device and reopen IP Monitor.','قفل گوشی را باز کنید و دوباره وارد برنامه شوید.'))
 const busy=p.working||!p.ready?hint(tr('Updating servers…','در حال به‌روزرسانی سرورها…')):''
 const entries=p.nodes.filter(e=>normalize(e.name+' '+e.kind+' '+city(e.name)).includes(normalize(query)))
 const ms=n=>n.ms>=0?n.ms:Number.MAX_SAFE_INTEGER
 if(sortBy==='speed')entries.sort((a,b)=>ms(a)-ms(b))
 if(sortBy==='name')entries.sort((a,b)=>a.name.localeCompare(b.name,fa?'fa':'en'))
 let rows=entries.map(e=>{
  const active=p.selected===e.id,info=profileInfo(e)
  return `<div class="srv ${active?'chosen':''}">`+
   btn('choose',`${flag(info.code)}<span class="identity"><span class="nameLine"><b class="ell" dir="auto">${esc(info.name)}</b>${active?done():''}</span><small>${esc(e.kind)}</small></span>${latency(e.ms)}`,'select',e.id,`aria-pressed="${active}"`)+
   labeled('entry','dots',tr('Server options','گزینه‌های سرور')+' '+info.name,'kebab',e.id)+'</div>'
 }).join('')
 if(!rows&&!busy)rows=query?empty('search',tr('No matches','سروری پیدا نشد'),tr('Try another server name.','نام دیگری را جست‌وجو کنید.')):empty('servers',tr('No servers yet','هنوز سروری ندارید'),tr('Add an HTTPS subscription, paste VLESS, VMess or Trojan links, or import a file.','اشتراک HTTPS یا لینک‌های VLESS، VMess و Trojan را وارد کنید یا فایل کانفیگ را انتخاب کنید.'))
 return controls+busy+`<div class="network">${rows}</div>`+sources+(p.nodes.length&&!testable?hint(tr('Separate ping is unavailable for WireGuard.','پینگ مستقل برای وایرگارد در دسترس نیست.')):'')
}

function graph(changes){
 // IP changes add one unit to the line. Older events fade with a 30-minute
 // half-life. Dot positions reflect the actual verified transition times.
 const events=changes.slice().reverse(),end=events.length?events[events.length-1].time:0
 const span=events.length>1?Math.max(1,end-events[0].time):1
 const pts=[]
 let last=0,strength=0,previousX=0
 for(const event of events){
  const x=143-(end-event.time)/span*125
  const factor=Math.pow(.5,Math.max(0,event.time-last)/1800000)
  if(pts.length&&x-previousX>23&&factor<.67)
   pts.push([(previousX+x)/2,strength*Math.sqrt(factor),false])
  strength=strength*factor+1
  pts.push([x,strength,true]);last=event.time;previousX=x
 }
 const max=Math.max(2,...pts.map(p=>p[1]))
 let d='M1 60',dots='',dotAt=-10,y0=60,x0=1
 for(const [x,v,mark] of pts){
  const y=60-v/max*43,m=(x0+x)/2
  d+=` C${m} ${y0} ${m} ${y} ${x} ${y}`
  if(mark&&x-dotAt>=7){
   dots+=`<circle cx="${x}" cy="${y}" r="6" fill="#40ffb9" opacity=".18"/><circle cx="${x}" cy="${y}" r="3.1" fill="white" stroke="#61ffbf" stroke-width=".7"/>`
   dotAt=x
  }
  x0=x;y0=y
 }
 if(!pts.length)d+=' H143'
 return `<svg viewBox="0 0 146 80" preserveAspectRatio="none" role="img" aria-label="${tr('IP change activity today','روند تغییرات آی‌پی امروز')}">
 <defs><linearGradient id="tint" x2="0" y2="1"><stop stop-color="#02e486" stop-opacity=".46"/><stop offset="1" stop-color="#02e486" stop-opacity="0"/></linearGradient></defs>
 <path d="${d} L143 80H1Z" fill="url(#tint)"/>
 <path d="${d}" fill="none" stroke="#39f1ae" stroke-width="1.55" stroke-linecap="round"/>${dots}</svg>`
}

function historyPage(){
 const logs=read(s.history,[]),today=new Date(),yesterday=new Date()
 yesterday.setDate(today.getDate()-1)
 const key=d=>d.toDateString(),changes=logs.filter(x=>key(new Date(x.time))===key(today)&&x.changed!==false)
 let date='',rows=''
 for(const [i,x] of logs.entries()){
  const when=new Date(x.time),day=key(when)
  if(date!==day){
   const label=day===key(today)?tr('Today','امروز'):day===key(yesterday)?tr('Yesterday','دیروز'):when.toLocaleDateString(fa?'fa-IR':'en-GB',{year:'numeric',month:'short',day:'numeric'})
   rows+=`<h3>${esc(label)}</h3>`;date=day
  }
  const clock=num(pad(when.getHours())+':'+pad(when.getMinutes()))
  const active=i===0&&online()&&s.ip===x.ip
  rows+=`<div class="event">${flag(x.code)}<span class="identity ${active?'bright':''}"><b class="ell">${esc(city(x.city)||country(x.code,x.country)||'—')}</b><small class="ell" dir="ltr">${esc(x.ip)}</small></span><time dir="ltr">${clock}</time></div>`
 }
 return `<div class="page">${header(menus().history,btn('clear',tr('Clear','پاک کردن'),'','',''+disabled(!logs.length)))}
 <div class="historyCard card"><div class="stats">${icon('pulse','mint')}<div><b>${tr('IP changes','تغییرات آی‌پی')}</b><strong>${num(changes.length)}</strong><small>${tr('Today','امروز')}</small></div></div><div class="chart">${graph(changes)}</div></div>
 <div class="historyItems">${rows||empty('history',tr('No IP history','تاریخچه خالی است'),tr('Your verified addresses will appear here.','آدرس‌های تأییدشده اینجا نمایش داده می‌شوند.'))}</div></div>`
}
const countriesRow=()=>row('globe',tr('Restricted countries','کشورهای محدودشده'),'countries',countryCount(setup?draft.countries.length:list(s.blocked).length))
const intervalRow=()=>row('timer',tr('Check interval','فاصله بررسی'),'interval',interval(setup?draft.seconds:s.seconds||60))
const alertsRow=()=>row('bell',tr('IP change alerts','هشدار تغییر آی‌پی'),'alerts','',setup?draft.alerts:s.alerts!==false)
function settings(){
 return `<div class="page settings">${header(menus().settings)}
 <h2>${tr('Protection','محافظت')}</h2>
 ${group(protectionRows()+countriesRow()+row('shield',tr('Android VPN settings','تنظیمات وی‌پی‌ان اندروید'),'android','','external'))}
 <h2>${tr('Monitoring','پایش')}</h2>
 ${group(row('target',tr('IP monitoring','پایش آی‌پی'),'monitor','',!!(s.active||s.wireRunning))+alertsRow()+intervalRow())}
 <h2>${tr('General','عمومی')}</h2>
 ${group(row('language',tr('Language','زبان'),'language',tr('English','فارسی'))+row('info',tr('About IP Monitor','درباره پایش آی‌پی'),'about'))}
 ${locks().length?btn('restore',tr('Restore blocked apps','رفع محدودیت برنامه‌ها'),'popLink yellow'):''}</div>`
}
const languages=()=>row('', 'English','lang','',!fa?'done':'','en','language')+row('', 'فارسی','lang','',fa?'done':'','fa','language')
const modeNames=()=>({vpn:tr('Built-in VPN','VPN داخلی'),monitor:tr('Monitor only','فقط پایش'),root:tr('Root firewall','فایروال روت')})
const guidance=()=>mode()==='vpn'?tr('Only selected apps use this VPN. It replaces the active VPN in this Android profile. Manually disconnecting, including from the notification, may restore direct internet.','فقط برنامه‌های منتخب از این VPN استفاده می‌کنند. این اتصال جایگزین VPN فعال می‌شود. قطع دستی، از جمله از طریق اعلان، ممکن است اینترنت مستقیم را برای این برنامه‌ها آزاد کند.'):mode()==='root'?tr('Requires root. Restore firewall access before uninstalling.','نیازمند روت است. پیش از حذف، محدودیت‌های فایروال را بردارید.'):tr('Leave the app list empty for general alerts. To monitor selected apps, allow usage access.','برای هشدار عمومی فهرست را خالی بگذارید. برای پایش برنامه‌های منتخب، دسترسی به مصرف را فعال کنید.')
function advanced(){
 return (mode()==='vpn'?'':row('external',tr('Usage access','دسترسی به مصرف'),'usage',s.usage?'✓':'','external'))+
 (mode()==='root'?row('shield',tr('Check root access','بررسی روت'),'rootTest',s.busy?'…':s.rootState==='ready'?'✓':s.rootState==='failed'?tr('Failed','ناموفق'):'','external'):'')+
 (locks().length?row('refresh',tr('Restore blocked apps','رفع محدودیت برنامه‌ها'),'restore',num(locks().length),'next','','yellow'):'')
}
function welcome(){
 let body='',footer=tr('Continue','ادامه')
 const head=`<header>${setup>1?labeled('back','next',tr('Back','بازگشت'),'back'):brand()}<span class="step" dir="ltr">${num(setup+' / 3')}</span></header>`
 if(setup===1){
  body=`<div class="intro"><div class="planet">${defaultGlobe()}</div></div>
  <div class="welcome"><h1>Choose language · انتخاب زبان</h1></div>${group(languages())}`
 }else if(setup===2){
  body=`<h1>${tr('Protected apps','برنامه‌های محافظت‌شده')}</h1>${hint(guidance())}
   ${group(row('bolt',tr('Protection','محافظت'),'mode',modeNames()[mode()])+row('apps',tr('Choose apps','انتخاب برنامه‌ها'),'apps',appCount(draft.apps.length))+advanced())}`
  if(mode()==='vpn'){
   body+=`<h2>${tr('Add a server','افزودن سرور')}</h2>`+importTiles()+hint(pool().working?tr('Importing…','در حال افزودن…'):selected()?tr('Selected','انتخاب شده')+' · '+selected().name:tr('Use your own VPN profile, or add one later on the Servers tab.','کانفیگ VPN خودتان را وارد کنید. بعداً هم از بخش سرورها می‌توانید آن را اضافه کنید.'))
  }
 }else{
  footer=draft.mode==='vpn'?tr('Save & finish','ذخیره و پایان'):tr('Start monitoring','شروع پایش')
  body=`<h1>${tr('Countries & alerts','کشورها و هشدارها')}</h1>`+hint(mode()==='vpn'?tr('A restricted exit pauses traffic for the selected apps while the VPN is running.','هنگام اجرای VPN، اگر کشور خروجی غیرمجاز باشد ترافیک برنامه‌های منتخب متوقف می‌شود.'):tr('Choose where IP Monitor should warn you.','کشورهایی را انتخاب کنید که می‌خواهید برای آن‌ها هشدار بگیرید.'))+
     group(countriesRow()+alertsRow()+intervalRow()+(mode()==='vpn'?'':row('shield',tr('VPN loss alerts','هشدار قطع VPN'),'vpnAlerts','',draft.vpnAlert)))+hint(tr('Public IP and approximate location are checked through ipwho.is.','آی‌پی عمومی و موقعیت تقریبی با ipwho.is بررسی می‌شوند.'))
 }
 return `<div class="page setup">${head}${body}<div class="tail">${btn('continue',footer,'primary')}</div></div>`
}


// Dialogs are separate from the page so status updates never erase a search,
// change a pending selection or drop the keyboard while the VPN is running.
function closeSheet(){
 if(!modal)return
 modal='';subject='';$('overlay').hidden=true;$('sheet').innerHTML='';$('screen').removeAttribute('inert');$('tabs').removeAttribute('inert')
}
function sheet(title,body,footer='',listView=false){
 $('overlay').hidden=false
 $('screen').setAttribute('inert','');$('tabs').setAttribute('inert','')
 $('sheet').setAttribute('aria-label',title)
 $('sheet').innerHTML=header(title,labeled('close','close',tr('Close','بستن')))+(listView?body:`<div class="sheetBody">${body}</div>`)+(footer?`<div class="sheetActions">${footer}</div>`:'')
}
function openSheet(id,value=''){
 modal=id;subject=value
 if(id==='apps'||id==='countries'){
  const apps=id==='apps'
  if(apps&&s.wireRunning)return showLock()
  chosen=new Set(apps?(setup?draft.apps:list(s.targets)):(setup?draft.countries:list(s.blocked)))
  available=apps?read(App.apps(),[]):regions.map(r=>({name:r[fa?2:1],id:r[0],other:r[1]+r[2]}))
  if(apps){
   const known=new Set(available.map(a=>a.id))
   for(const name of chosen)if(!known.has(name))available.push({id:name,name:tr('App unavailable','برنامه در دسترس نیست')})
  }
  available.sort((a,b)=>Number(chosen.has(b.id))-Number(chosen.has(a.id))||a.name.localeCompare(b.name,fa?'fa':'en'))
  sheetQuery=''
 }
 paintSheet()
}
function showLock(){
 modal='locked'
 sheet(tr('VPN is active','VPN فعال است'),hint(tr('Disconnect before changing apps or protection mode. Disconnecting can restore direct internet.','برای تغییر برنامه‌ها یا حالت محافظت، ابتدا اتصال را قطع کنید. قطع اتصال می‌تواند اینترنت مستقیم را آزاد کند.')),btn('disconnect',tr('Disconnect','قطع اتصال'),'primary'))
}
function choiceList(){
 const q=normalize(sheetQuery),apps=modal==='apps'
 $('choices').innerHTML=available.filter(a=>!q||normalize(a.name+a.id+(a.other||'')).includes(q)).map(a=>
  btn('pick',(apps?'':flag(a.id))+`<span class="fill ell">${esc(a.name)}${apps?`<small class="ell" dir="ltr">${esc(a.id)}</small>`:''}</span><span class="box ${chosen.has(a.id)?'selected':''}">${icon('check')}</span>`,'listRow',a.id,`aria-pressed="${chosen.has(a.id)}"`)).join('')||hint(tr('No matches','نتیجه‌ای یافت نشد'))
 $('count').textContent=apps?appCount(chosen.size):countryCount(chosen.size)
}
function paintSheet(){
 const title=tr('Kill switch','قطع اضطراری'),save=tr('Save','ذخیره'),current=mode()
 switch(modal){
  case 'apps':case 'countries':{
   const apps=modal==='apps'
   const top=search('filterItems',apps?tr('Search apps','جست‌وجوی برنامه‌ها'):tr('Search countries','جست‌وجوی کشورها'),sheetQuery)+
   `<div class="inline"><span class="small muted" id="count"></span>${btn('deselect',tr('Deselect all','لغو انتخاب همه'),'popLink')}</div>`+
   `<div id="choices" class="chooseList"></div>`
   sheet(apps?tr('Protected apps','برنامه‌های محافظت‌شده'):tr('Restricted countries','کشورهای محدودشده'),top,btn('saveChoices',save,'primary'),true);choiceList();break
  }
  case 'language':sheet(tr('Language','زبان'),languages());break
  case 'add':sheet(tr('Add server','افزودن سرور'),importTiles()+row('link',tr('Manage subscriptions','مدیریت اشتراک‌ها'),'feeds',num(pool().sources.length))+hint(tr('Use an HTTPS subscription, one share link per line, or a WireGuard, Xray JSON or text file.','اشتراک HTTPS، هر لینک در یک خط، یا فایل وایرگارد، Xray JSON یا متنی را وارد کنید.')));break
  case 'feeds':{
   let body=pool().sources.map(i=>`<div class="inline"><b class="ell" dir="ltr">${esc(i.host)}</b><span class="muted small">${num(pool().nodes.filter(n=>n.feed===i.id).length)}</span></div><div class="controls">${btn('refreshFeed',icon('refresh')+tr('Refresh','به‌روزرسانی'),'control mint',i.id)}${btn('delete',icon('trash')+tr('Delete','حذف'),'control red',i.id)}</div>`).join('')
   sheet(tr('Subscriptions','اشتراک‌ها'),body||hint(tr('No subscriptions saved.','اشتراکی ذخیره نشده است.')),btn('sub',tr('Add subscription','افزودن اشتراک'),'primary'));break
  }
  case 'sort':sheet(tr('Sort servers','مرتب‌سازی سرورها'),Object.entries(sorts()).map(([k,v])=>row('',v,'setSort','',k===sortBy?'done':'',k)).join(''));break
  case 'entry':{
   const e=pool().nodes.find(e=>e.id===subject)
   if(!e){closeSheet();break}
   const chosen=e.id===pool().selected
   sheet(e.name,hint(e.kind)+(chosen&&s.wire==='up'?'':row('servers',chosen?tr('Connect','اتصال'):s.wireRunning?tr('Switch server','تعویض سرور'):tr('Select server','انتخاب سرور'),chosen?'retry':'choose','','next',subject))+
    (e.kind==='WireGuard'?'':row('pulse',tr('Ping server','پینگ سرور'),'ping','','',subject))+
    (e.feed?row('link',tr('Manage subscriptions','مدیریت اشتراک‌ها'),'feeds'):'')+row('trash',tr('Delete server','حذف سرور'),'delete','','',subject,'red'));break
  }
  case 'clear':sheet(tr('Clear history?','پاک کردن تاریخچه؟'),hint(tr('Your last IP is kept for comparison.','آخرین آی‌پی برای مقایسه باقی می‌ماند.')),btn('erase',tr('Clear','پاک کردن'),'primary'));break
  case 'interval':{
   const current=setup?draft.seconds:s.seconds||60
   sheet(tr('Check interval','فاصله بررسی'),[15,30,60,300,900].map(n=>row('',interval(n),'setInterval','',n===current?'done':'',n)).join(''));break
  }
  case 'mode':{
   if(s.wireRunning){showLock();break}
   const options=Object.entries(modeNames()).map(([k,v])=>row(k==='vpn'?'shield':k==='monitor'?'target':'bolt',v,'setMode','',k===current?'done':'',k)).join('')
   sheet(title,options+hint(guidance())+(setup?'':advanced())+
    hint(tr('Built-in VPN pauses selected traffic on a failed check or restricted country. Monitor only sends alerts without blocking.','VPN داخلی در صورت ناموفق بودن بررسی یا کشور غیرمجاز، ترافیک منتخب را متوقف می‌کند. حالت «فقط پایش» صرفاً هشدار می‌دهد.')));break
  }
  case 'monitor':sheet(tr('IP monitoring','پایش آی‌پی'),hint(tr('IP checks run with the built-in VPN to enforce country rules. To stop checks, disconnect the VPN.','بررسی آی‌پی برای اجرای محدودیت کشورها همراه VPN داخلی انجام می‌شود. برای توقف آن VPN را قطع کنید.')),btn(s.wireRunning?'disconnect':'retry',s.wireRunning?tr('Disconnect','قطع اتصال'):tr('Connect VPN','اتصال VPN'),'primary'));break
  case 'notifications':sheet(tr('Notifications','اعلان‌ها'),
   ((!s.allowed||s.wireMuted||s.warningDisabled)?hint(tr('Check Android permissions and the VPN notification channel.','مجوز اعلان و کانال VPN را در اندروید بررسی کنید.'),true):'')+
   row('bell',tr('Android notification settings','تنظیمات اعلان اندروید'),'permissions','','external')+
   alertsRow()+(!wire()?row('shield',tr('VPN loss alerts','هشدار قطع VPN'),'vpnAlerts','',s.vpnAlert!==false):'')+
   row('globe',tr('Show location on globe','نمایش موقعیت روی کره'),'map','',s.map!==false)+
   hint(tr('Expand the ongoing VPN notification to disconnect immediately. This may restore direct internet for selected apps.','برای قطع فوری، اعلان دائمی VPN را باز کنید و «قطع اتصال» را بزنید. ممکن است اینترنت مستقیم برنامه‌های منتخب برقرار شود.')));break
  case 'about':sheet(tr('About IP Monitor','درباره پایش آی‌پی'),hint('IP Monitor · 1.7.1 Release')+
   hint(tr('IP and approximate location are checked through ipwho.is. The globe is rendered offline. Detection can lag between checks.','آی‌پی و موقعیت تقریبی با ipwho.is بررسی می‌شوند. کرهٔ زمین آفلاین است. تشخیص تغییر بین دو بررسی می‌تواند تأخیر داشته باشد.'))+
   row('bell',tr('Notifications & map','اعلان‌ها و نقشه'),'notifications')+row('bolt',tr('Protection mode','حالت محافظت'),'mode',modeNames()[mode()])+advanced()+
   hint('WireGuard · Xray · Natural Earth · flag-icons · DM Sans · Vazirmatn'));break
  case 'activate':sheet(tr('Use built-in VPN?','از VPN داخلی استفاده شود؟'),hint(tr('This switches on the per-app kill switch and replaces your active VPN. You can choose apps before connecting.','با این کار قطع اضطراری برنامه‌های منتخب فعال می‌شود و VPN داخلی جایگزین VPN فعلی خواهد شد. پیش از اتصال می‌توانید برنامه‌ها را انتخاب کنید.')),btn('enableVpn',tr('Use built-in VPN','استفاده از VPN داخلی'),'primary'));break
 }
}
function canSave(type,apps){
 if(s.busy){showToast(tr('Wait for the firewall operation.','منتظر پایان عملیات فایروال بمانید.'));return false}
 if(type==='vpn'&&locks().length){showToast(tr('Restore blocked apps first.','ابتدا محدودیت برنامه‌ها را بردارید.'));return false}
 if(type!=='vpn'&&apps.length&&!s.usage){showToast(tr('Allow usage access for selected apps.','برای برنامه‌های منتخب دسترسی به مصرف را فعال کنید.'));return false}
 if(type==='root'&&(!apps.length||s.rootState!=='ready')){showToast(tr('Select apps and check root access.','برنامه‌ها را انتخاب و روت را بررسی کنید.'));return false}
 return true
}
function saveMode(type,apps){
 if(s.wireRunning){showLock();return false}
 if(!canSave(type,apps))return false
 App.targets(apps.join(','),type==='root',type==='vpn')
 s=state()
 return true
}
function saveChoices(){
 if(modal==='countries'){
  const countries=Array.from(chosen).sort()
  if(setup)draft.countries=countries
  else{
   configure({blocked:countries.join(',')})
   if(s.wireRunning)showToast(tr('Changes apply on the next IP check.','تغییرات در بررسی بعدی اعمال می‌شوند.'))
  }
 }else{
  const apps=Array.from(chosen)
  if(setup)draft.apps=apps
  else if(!saveMode(mode(),apps))return
 }
 closeSheet();update(true)
}
function stepForward(){
 if(setup===2){
  if(mode()==='vpn'&&!draft.apps.length){openSheet('apps');showToast(tr('Choose at least one app.','حداقل یک برنامه انتخاب کنید.'));return}
  if(!canSave(mode(),draft.apps))return
 }
 if(setup===3){
  if(!saveMode(draft.mode,draft.apps))return
  configure({...draft,blocked:draft.countries.join(',')})
  setup=0;tab='home'
  if(draft.mode!=='vpn')App.start()
 }else setup++
 update(true,true)
}
function begin(){
 if(wire()){
  if(!s.profile){navigate('servers');showToast(tr('Add or select a server first.','ابتدا یک سرور اضافه یا انتخاب کنید.'));return}
  if(!s.targets){openSheet('apps');showToast(tr('Choose a protected app.','برنامهٔ مورد نظر را انتخاب کنید.'));return}
  if(s.wire==='stopping'||pool().working)return
 }
 App.start()
}
function navigate(id){
 closeSheet();tab=id;query='';update(true,true)
}
function goBack(){
 if(modal){closeSheet();return true}
 if(setup>1){setup--;update(true,true);return true}
 if(tab!=='home'){navigate('home');return true}
 return false
}


// Only fixed action names reach the native bridge. Names, IPs, feed hosts and
// IDs from outside the application are escaped before inclusion in markup.
function dispatch(action,value,element){
 switch(action){
  case 'tab':navigate(value);return
  case 'servers':navigate('servers');return
  case 'back':goBack();return
  case 'continue':stepForward();return
  case 'close':closeSheet();return
  case 'notifications':case 'add':case 'interval':case 'sort':case 'feeds':case 'entry':
  case 'apps':case 'countries':case 'language':case 'mode':case 'about':case 'clear':
   openSheet(action,value);return
  case 'switch':openSheet('mode');return
  case 'monitor':if(wire())openSheet('monitor');else s.active?App.stop():App.start();break
  case 'usage':App.usage();return
  case 'android':App.vpnSettings();return
  case 'rootTest':App.checkRoot();break
  case 'restore':App.unlock();break
  case 'permissions':App.permissions();return
  case 'copy':if(online()&&s.ip){App.copy();showToast(tr('IP copied','آی‌پی کپی شد'))}return
  case 'disconnect':closeSheet();if(s.wireRunning)App.disconnect();return
  case 'power':
   if(s.wireRunning)App.disconnect()
   else if(s.active&&!wire())App.stop()
   else begin()
   return
  case 'retry':closeSheet();if(!wire())openSheet('activate');else begin();return
  case 'erase':App.clear();closeSheet();break
  case 'lang':fa=value==='fa';App.language(fa);closeSheet();break
  case 'setSort':sortBy=value;closeSheet();break
  case 'setInterval':if(setup)draft.seconds=+value;else configure({seconds:+value});closeSheet();break
  case 'setMode':
   if(setup){draft.mode=value;closeSheet();break}
   if(value==='root'&&(!s.usage||s.rootState!=='ready'||!s.targets)){
    modal='rootSetup';sheet(modeNames().root,hint(tr('Only on rooted phones. Verify root and select apps. Restore blocked apps before uninstalling.','فقط برای گوشی روت‌شده. روت را بررسی و برنامه‌ها را انتخاب کنید. پیش از حذف، محدودیت‌ها را بردارید.'))+
     row('external',tr('Usage access','دسترسی به مصرف'),'usage',s.usage?'✓':'','external')+
     row('shield',tr('Check root access','بررسی روت'),'rootTest',s.rootState==='ready'?'✓':'','external')+
     row('apps',tr('Protected apps','برنامه‌های محافظت‌شده'),'apps',appCount(list(s.targets).length)),btn('setMode',tr('Enable','فعال‌سازی'),'primary','root'));return
   }
   if(value==='monitor'&&s.targets&&!s.usage){
    modal='general'
    sheet(modeNames().monitor,hint(tr('App-specific alerts need usage access. Allow it, or clear the selected apps to monitor all IP changes.','هشدار برنامه‌های منتخب به دسترسی به مصرف نیاز دارد. آن را فعال کنید یا انتخاب برنامه‌ها را برای پایش عمومی بردارید.'))+row('external',tr('Usage access','دسترسی به مصرف'),'usage','','external'),btn('general',tr('Clear selection & continue','حذف انتخاب و ادامه'),'primary'));return
   }
   if(saveMode(value,list(s.targets)))closeSheet()
   break
  case 'general':if(saveMode('monitor',[]))closeSheet();break
  case 'enableVpn':
   if(saveMode('vpn',list(s.targets))){closeSheet();navigate('home');if(!s.targets)openSheet('apps')}
   return
  case 'alerts':case 'vpnAlerts':case 'map':{
   const key=action==='vpnAlerts'?'vpnAlert':action
   if(setup)draft[key]=!draft[key]
   else{
    const enable=s[key]===false
    configure({[key]:enable})
    if(enable&&key!=='map'&&!s.allowed)App.permissions()
   }
   break
  }
  case 'pick':{
   chosen.has(value)?chosen.delete(value):chosen.add(value)
   element.setAttribute('aria-pressed',String(chosen.has(value)))
   element.querySelector('.box').classList.toggle('selected',chosen.has(value))
   $('count').textContent=modal==='apps'?appCount(chosen.size):countryCount(chosen.size)
   return
  }
  case 'deselect':chosen.clear();choiceList();return
  case 'saveChoices':saveChoices();return
  case 'choose':
   closeSheet()
   if(pool().working||['starting','checking','stopping'].includes(s.wire)){showToast(tr('Please wait for the connection update.','کمی صبر کنید تا وضعیت اتصال مشخص شود.'));return}
   if(value!==pool().selected)App.useServer(value)
   if(!wire())openSheet('activate')
   else if(s.wireRunning||value===pool().selected)navigate('home')
   break
  case 'ping':closeSheet();App.ping(value);break
  case 'cancelPing':App.ping('cancel');break
  case 'sub':closeSheet();App.subscription();return
  case 'paste':closeSheet();App.pasteProfile();return
  case 'file':closeSheet();App.profile();return
  case 'refreshFeed':closeSheet();App.refreshFeed(value);break
  case 'delete':closeSheet();App.deleteServer(value);return
 }
 update(true)
}
let signature='',lastPage=''
function update(force=false,animate=false){
 const next=state()
 if(!next.pool)return
 const recovered=!s.pool
 s=next;fa=!!s.fa
 if(recovered){setup=s.setup?0:1;draft=loadDraft()}
 document.documentElement.lang=fa?'fa':'en'
 document.documentElement.dir=fa?'rtl':'ltr'
 const page=setup?'setup'+setup:tab
 const sig=JSON.stringify([page,Math.floor((Date.now()-new Date().getTimezoneOffset()*60000)/86400000),s.fa,s.integrated,s.kill,s.targets,s.blocked,s.seconds,s.map,s.alerts,s.vpnAlert,s.allowed,s.warningDisabled,s.wireMuted,s.usage,s.rootState,s.busy,locks(),s.profile,s.kind,s.noTLS,s.active,s.sampled,s.vpn,s.error,s.lost,s.wire,s.wireIP,s.wireRunning,s.ip,tab==='history'?s.history:0,tab==='home'&&s.current?[locationRow().city,locationRow().lat,locationRow().lon]:'',pool()])
 if(!force&&sig===signature){
  if(page==='home'&&wire()&&s.wire==='up'&&$('elapsed'))$('elapsed').textContent=timeText()
  return
 }
 const changed=lastPage!==page
 lastPage=page;signature=sig
 if(!changed&&page==='servers'&&$('networkBody')){
  $('networkBody').innerHTML=network()
 }else{
  const area=$('screen'),previous=area.scrollTop
  paintTabs()
  area.innerHTML=setup?welcome():({home:connection,servers,history:historyPage,settings})[tab]()
  if(animate||changed)area.firstElementChild.classList.add('enter')
  area.scrollTop=changed?0:previous
  const canvas=$('earth')
  if(canvas)requestAnimationFrame(()=>{
   if(canvas.isConnected)drawEarth(canvas,+(canvas.dataset.lat||37.77),+(canvas.dataset.lon||-122.42),fa)
  })
 }
 if(['notifications','mode','feeds','about','monitor'].includes(modal))paintSheet()
}
document.addEventListener('click',event=>{
 if(event.target===$('overlay')){closeSheet();return}
 const b=event.target.closest('button[data-do]')
 if(!b||b.disabled||(modal&&!$('sheet').contains(b)))return
 dispatch(b.dataset.do,b.dataset.value,b)
})
document.addEventListener('input',event=>{
 if(event.target.id==='serverSearch'){query=event.target.value;$('networkBody').innerHTML=network()}
 if(event.target.id==='filterItems'){sheetQuery=event.target.value;choiceList()}
})
document.addEventListener('keydown',e=>{if(e.key==='Escape')goBack()})
document.addEventListener('visibilitychange',()=>{if(!document.hidden)update()})
window.addEventListener('focus',()=>update())
update(true,true)
setInterval(()=>{if(!document.hidden)update()},800)

