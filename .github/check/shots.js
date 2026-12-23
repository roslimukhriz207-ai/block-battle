// Temporary check: opens the browser version in Chromium and saves screenshots in both languages.
const { chromium } = require('playwright');
(async () => {
  const b = await chromium.launch({ args: ['--use-gl=swiftshader', '--enable-unsafe-swiftshader', '--autoplay-policy=no-user-gesture-required'] });
  const errors = [];
  const shot = async (p, name) => { await p.waitForTimeout(700); await p.screenshot({ path: `shots/${name}.png` }); };
  for (const lang of ['ms', 'en']) {
    for (const dev of [{ n: 'phone', vp: { width: 844, height: 390 }, touch: true }, { n: 'pc', vp: { width: 1366, height: 768 }, touch: false }]) {
      const ctx = await b.newContext({ viewport: dev.vp, hasTouch: dev.touch, isMobile: dev.touch, deviceScaleFactor: 1 });
      await ctx.addInitScript(l => { if (!localStorage.getItem('perangrobotkotak.lang')) localStorage.setItem('perangrobotkotak.lang', l); }, lang);
      const p = await ctx.newPage();
      p.on('pageerror', e => errors.push(`${lang}/${dev.n}: ${e.message}`));
      await p.goto('http://localhost:8080/?bbtest'); await p.waitForTimeout(1500);
      const tag = `${lang}-${dev.n}`;
      await shot(p, `${tag}-1-menu`);
      if (dev.n === 'pc') { await p.evaluate(() => document.querySelector('.card').scrollTo(0, 9999)); await shot(p, `${tag}-1b-menu-bottom`); }
      await p.evaluate(() => __bb.openLook()); await shot(p, `${tag}-2-mylook`); await p.evaluate(() => __bb.closeLook());
      await p.evaluate(() => __bb.openFriends()); await shot(p, `${tag}-3-friends`);
      await p.evaluate(() => __bb.mpHost()); await p.waitForTimeout(4000); await shot(p, `${tag}-4-lobby`);
      await p.evaluate(() => __bb.$('mpTvt').click()); await shot(p, `${tag}-5-lobby-tvt`);
      await p.evaluate(() => __bb.mpStartGame()); await p.waitForTimeout(300); await shot(p, `${tag}-6-tvt-start`);
      await p.evaluate(() => __bb.mpEndMatch()); await p.evaluate(() => __bb.leaveMp());
      await p.evaluate(() => __bb.startGame()); await p.waitForTimeout(400); await shot(p, `${tag}-7-wave1`);
      await p.evaluate(() => { for (let i = 0; i < 4; i++) __bb.damage(__bb.player); }); await p.waitForTimeout(200);
      await p.keyboard.press('Escape'); await shot(p, `${tag}-8-pause`);
      await p.keyboard.press('Escape'); await p.waitForTimeout(300);
      for (let i = 0; i < 40 && await p.evaluate(() => __bb.st()) === 'play'; i++) { await p.evaluate(() => __bb.damage(__bb.player)); await p.waitForTimeout(120); }
      await shot(p, `${tag}-9-gameover`);
      await ctx.close();
    }
  }
  // switching language on the menu
  const ctx = await b.newContext({ viewport: { width: 1366, height: 768 } }); const p = await ctx.newPage();
  await p.goto('http://localhost:8080/?bbtest'); await p.waitForTimeout(1200);
  const before = await p.evaluate(() => [document.documentElement.lang, __bb.$('play').textContent]);
  await p.click('#lgEn'); const after = await p.evaluate(() => [document.documentElement.lang, __bb.$('play').textContent, localStorage.getItem('perangrobotkotak.lang')]);
  await p.reload(); await p.waitForTimeout(1200); const reload = await p.evaluate(() => [document.documentElement.lang, __bb.$('play').textContent]);
  await shot(p, 'switch-en-after-reload');
  console.log('switch: first open', before, '| after ENGLISH', after, '| after reload', reload);
  console.log('page errors:', errors.length ? errors : 'none');
  await b.close();
  if (errors.length) process.exit(1);
})();
