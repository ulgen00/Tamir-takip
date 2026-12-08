const { chromium } = require('playwright');
(async () => {
  const b = await chromium.launch();
  for (const m of ['header', 'search']) for (const [w, h] of [[5244, 2950], [3840, 2560], [1920, 1280]]) {
    const p = await b.newPage({ viewport: { width: w, height: h }, deviceScaleFactor: 1 });
    await p.goto('file://' + __dirname + '/tasarim.html?m=' + m); await p.waitForTimeout(600);
    await p.screenshot({ path: `${m === 'header' ? 'header' : 'search-results'}-${w}x${h}.png` }); await p.close();
  }
  await b.close();
})();
