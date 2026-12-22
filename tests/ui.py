"""Optional WebView UI checks. Install playwright and its Chromium or set CHROMIUM.
Run with python tests/ui.py from the project directory. No real VPN data used.
"""
from pathlib import Path
import os, re
from playwright.sync_api import sync_playwright
ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'assets'
ORIGIN = 'https://appassets.androidplatform.net/assets/'
START = ORIGIN + 'index.html'
errors = []
def respond(route):
    url = route.request.url
    if not url.startswith(ORIGIN):
        errors.append('unexpected remote URL')
        route.abort()
        return
    name = url[len(ORIGIN):]
    if not re.fullmatch(r'index[.]html|[a-z0-9_-]+[.](css|js|woff2|webp)|flags/[a-z]{2}[.]svg', name):
        errors.append('invalid local request ' + name)
        route.abort()
        return
    route.fulfill(path=ASSETS / name)
def load(b, first=False):
    page = b.new_page(viewport={'width':380,'height':700},is_mobile=True,has_touch=True)
    page.set_default_timeout(3700)
    page.route('**/*',respond)
    page.on('pageerror', lambda e: errors.append(str(e)))
    page.on('console', lambda msg: errors.append(msg.text) if msg.type=='error' else None)
    demo = (ROOT / 'tests/bridge.js').read_text(encoding="utf-8")
    if first:
        demo += """\nObject.assign(demo,{setup:false,fa:false,wireRunning:false,wire:'idle',targets:'',blocked:'',ip:'',current:'',profile:false,history:'[]',integrated:false});demo.pool.nodes=[];demo.pool.selected='';"""
    page.add_init_script(script=demo)
    response = page.goto(START)
    assert response.status==200 and page.url==START and response.headers['content-type'].startswith('text/html')
    page.wait_for_selector('#screen > :not(#startup)')
    page.evaluate('document.fonts.ready')
    return page
def click(page,action,value=None):
    query = '[data-do="'+action+'"]'
    if value is not None: query += '[data-value="'+str(value)+'"]'
    page.locator(query).filter(visible=True).last.click()
def inspect(b):
    page=load(b)
    def tap(*a): click(page,*a)
    assert page.inner_text('#elapsed')=='00:42:18'
    page.wait_for_selector('#earth[width="940"]')
    tap('power')
    assert page.evaluate('calls.pop()[0]')=='disconnect'
    tap('copy');assert page.evaluate('calls.pop()[0]')=='copy'
    tap('apps');assert page.locator('#sheet [data-do=disconnect]').count()==1
    tap('close');tap('servers')
    page.fill('#serverSearch','san francisco')
    assert page.locator('.srv').count()==1
    page.fill('#serverSearch','')
    tap('sort');tap('setSort','name')
    assert page.locator('.nameLine b').first.inner_text()=='Frankfurt'
    tap('sub');tap('paste');tap('file')
    assert page.evaluate('calls.splice(0).map(x=>x[0])')==['subscription','pasteProfile','profile']
    tap('ping','');assert page.evaluate('calls.pop()')==['ping','']
    tap('entry','srv2');tap('ping','srv2')
    assert page.evaluate('calls.pop()')==['ping','srv2']
    tap('choose','srv1')
    assert page.evaluate('demo.pool.selected')=='srv1'
    tap('tab','history')
    assert page.locator('.event').count()==7
    tap('clear');tap('erase')
    assert page.locator('.event').count()==0
    tap('tab','settings');tap('interval');tap('setInterval',30)
    assert page.evaluate('demo.seconds')==30
    tap('countries');page.fill('#filterItems','Germany');tap('pick','DE');tap('saveChoices')
    assert page.evaluate('demo.blocked')=='CA'
    tap('language');tap('lang','fa')
    assert page.evaluate('document.documentElement.dir')=='rtl'
    tap('tab','home');assert page.inner_text('#elapsed')=='۰۰:۴۲:۱۸'
    page.evaluate("Object.assign(demo,{wire:'idle',wireRunning:false});update()")
    assert page.locator('.pin').count()==0
    assert page.locator('[data-do=copy]').count()==0
    tap('apps');tap('pick','org.test.browser');tap('saveChoices')
    assert page.evaluate('demo.targets')=='com.example.app,org.test.browser'
    tap('power');assert page.evaluate('calls.pop()[0]')=='start'
    page.evaluate("""Object.assign(demo,{wire:'up',wireRunning:true,ip:'2001:0db8:aa00:ff00:0000:abcd:1289:2345'});
    demo.pool.nodes[1].name='<img src=x onerror=alert(1)> '+'VeryLongName'.repeat(5);
    demo.current=JSON.stringify({lat:51.5,lon:-.14,city:'VeryLongCityName'.repeat(3),code:'GB'});update(true)""")
    for w,h in [(320,568),(360,640),(380,700),(412,835),(600,900),(720,360)]:
        page.set_viewport_size({'width':w,'height':h})
        for lang in ['fa','en']:
            page.evaluate("fa=>{App.language(fa);update(true)}",lang=='fa')
            for name in ['home','servers','history','settings']:
                page.evaluate('tab=>navigate(tab)',name)
                assert page.evaluate("document.getElementById('screen').scrollWidth<=innerWidth+1"), (w,h,lang,name)
                assert not page.locator('img[onerror]').count()
                assert page.locator('#tabs .on').count()==1
        print('Layouts',w,h,'EN/FA PASS')
    page.evaluate("Object.assign(demo,{wire:'restricted',wireRunning:true});navigate('home')")
    assert page.locator('[data-do=retry]').is_visible() and page.locator('#mainAction').is_visible()
    page.close()
    print('Home, server management, sorting, restricted traffic, history, settings and escaping PASS')
def onboard(b):
    page=load(b,True)
    def tap(*a): click(page,*a)
    def check_globe(direction):
        assert page.locator('#earth').count()==0
        page.wait_for_function('''d => {
          const g=document.querySelector('.intro .defaultGlobe');
          return g && g.src.endsWith("globe-"+d+".webp") && g.complete && g.naturalWidth===940;
        }''',arg=direction)
    check_globe('ltr')
    tap('lang','fa')
    check_globe('rtl')
    tap('continue');tap('apps');tap('pick','org.test.browser');tap('saveChoices')
    tap('continue');tap('countries');page.fill('#filterItems','Canada')
    tap('pick','CA');tap('saveChoices');tap('continue')
    assert page.evaluate("demo.setup && demo.integrated && demo.targets=='org.test.browser' && demo.blocked=='CA'")
    tap('power')
    assert page.locator('#serverSearch').count()==1 and page.locator('.emptyState').count()==1
    page.close()
    print('Clean install, language, app scope, restricted countries, no server PASS')
def delayed_bridge(browser):
    page=browser.new_page(viewport={'width':360,'height':720})
    page.route('**/*', respond)
    page.add_init_script(script=(ROOT/'tests/bridge.js').read_text(encoding="utf-8")+
        "\nwindow.originalState=App.state;App.state=()=> '{}';")
    page.goto(START)
    assert page.locator('#startup').is_visible()
    page.evaluate("()=>{App.state=window.originalState}")
    page.wait_for_selector('#mainAction')
    assert page.inner_text('#elapsed')=='00:42:18'
    page.close()
    print('Delayed Android state on upgrade PASS')

if __name__=='__main__':
    with sync_playwright() as pw:
        browser=pw.chromium.launch(executable_path=os.getenv('CHROMIUM') or None,headless=True,args=['--disable-gpu','--disable-dev-shm-usage'])
        try:
            inspect(browser)
            onboard(browser)
            delayed_bridge(browser)
        finally:
            browser.close()
            if errors:print('Web errors:',errors[:10])
        assert not errors, errors[:10]
