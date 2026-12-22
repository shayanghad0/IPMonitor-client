// Optional asset build, only needed after changes to the projection or map.
// Run with Playwright and its Chromium, or specify an executable in CHROMIUM.
const fs = require('node:fs')
const path = require('node:path')
const { chromium } = require('playwright')
const asset = name => path.resolve(__dirname, '../assets', name)

async function compile() {
  const browser = await chromium.launch({executablePath: process.env.CHROMIUM || undefined, args:['--disable-gpu']})
  try {
    const page = await browser.newPage()
    for (const name of ['earth.js', 'globe.js']) await page.addScriptTag({path:asset(name)})
    for (const dir of ['ltr','rtl']) {
      const result = await page.evaluate(rtl => earthRenderer(37.77,-122.42,rtl).toDataURL('image/webp',.96), dir==='rtl')
      if (!result.startsWith('data:image/webp;base64,')) throw Error('WebP encoder unavailable')
      const name = 'globe-' + dir + '.webp'
      fs.writeFileSync(asset(name), Buffer.from(result.split(',')[1], 'base64'))
      console.log(name, fs.statSync(asset(name)).size)
    }
  } finally { await browser.close() }
}
compile().catch(err => {console.error(err); process.exitCode = 1})
