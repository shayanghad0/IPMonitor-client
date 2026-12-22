const fs=require('fs'),p=require('path'),run=(exe,...args)=>require('child_process').execFileSync(exe,args,{stdio:'inherit'})
const win=process.platform==='win32',sdk=process.env.ANDROID_HOME||process.env.ANDROID_SDK_ROOT,j=p.join(process.env.JAVA_HOME,'bin'),b=p.join(sdk,'build-tools','35.0.0'),lib=p.join(sdk,'platforms','android-35','android.jar')
const tool=name=>p.join(b,name+(win?'.exe':'')),java=(...a)=>run(p.join(j,'java'),...a)
const key=p.resolve(process.env.IPMONITOR_KEYSTORE||p.join(require('os').homedir(),'.ipmonitor','IPMonitor-Release.p12'))
const pass=process.env.IPMONITOR_SIGN_PASS
if(!fs.existsSync(key))throw new Error('Release key missing: '+key+' — see README-FA.txt')
if(!pass)throw new Error('Use Build-Release.bat or provide IPMONITOR_SIGN_PASS')
delete process.env.IPMONITOR_SIGN_PASS
fs.rmSync('out',{recursive:true,force:true});fs.mkdirSync('out/classes',{recursive:true})
run(tool('aapt'),'package','-f','-M','AndroidManifest.xml','-S','res','-A','assets','-I',lib,'-F','out/raw.apk','-J','out')
run(p.join(j,'javac'),'-encoding','UTF-8','-g:none','-source','8','-target','8','-bootclasspath',lib+p.delimiter+p.join(b,'core-lambda-stubs.jar'),'-classpath','vendor/config.jar'+p.delimiter+'vendor/xray.jar','-d','out/classes','Wire.java','ProbeGate.java','Vault.java','Catalog.java','Servers.java','ProxyProfile.java','XEngine.java','ExitProbe.java','Profile.java','GoBackend.java','Main.java','UiClient.java','Monitor.java','Rules.java','Guard.java','Policy.java','out/R.java')
run(p.join(j,'jar'),'cf','out/app.jar','-C','out/classes','.')
java('-cp',p.join(b,'lib','d8.jar'),'com.android.tools.r8.D8','--release','--min-api','26','--lib',lib,'--output','out','out/app.jar','vendor/config.jar','vendor/xray.jar')
fs.cpSync('vendor/jni','out/lib',{recursive:true})
process.chdir('out');run(tool('aapt'),'add','raw.apk','classes.dex',...fs.readdirSync('lib').flatMap(a=>fs.readdirSync('lib/'+a).map(n=>'lib/'+a+'/'+n)));run(tool('zipalign'),'-P','16','-f','4','raw.apk','aligned.apk')

const output='../IPMonitor-1.7.1-Release.apk'
const sign=(...args)=>java('-jar',p.join(b,'lib','apksigner.jar'),...args)
process.env.IPMONITOR_SIGN_PASS=pass
try{
 sign('sign','--ks',key,'--ks-type','PKCS12','--ks-key-alias','ipmonitor','--ks-pass','env:IPMONITOR_SIGN_PASS','--v2-signing-enabled','true','--v3-signing-enabled','true','--v4-signing-enabled','false','--out','signed.apk','aligned.apk')
}finally{delete process.env.IPMONITOR_SIGN_PASS}
sign('verify','--verbose','--print-certs','signed.apk')
run(tool('zipalign'),'-c','-P','16','4','signed.apk')
fs.copyFileSync('signed.apk',output)
