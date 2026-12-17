const assert = require('node:assert/strict');
const test = require('node:test');
const vm = require('node:vm');
const fs = require('node:fs');
const source = fs.readFileSync('static/app.js','utf8').split('/* ───────── البدء ───────── */')[1];
function quickStart(search, values) {
  const calls = [];
  const env = {
    QUICK: true, NATIVE: true, S: {},
    api: () => { calls.push('api'); return new Promise(() => {}); },
    URLSearchParams, TextDecoder, atob, extractUrl: (str) => str,
    location: { search }, history: { replaceState() {} },
    document: { documentElement: {dataset: {quickSettings: values, theme: 'neon'}} },
    applyTheme(theme) { calls.push(['theme', theme]); },
    $: () => ({remove() { calls.push('remove'); }}),
    startShare(urls) { calls.push(['share', urls, env.S.settings]); }
  };
  vm.runInNewContext(source, env);
  return JSON.parse(JSON.stringify(calls));
}
test('shares immediately using saved preferences without a settings request', () => {
  const pref = {theme:'classic',video_height:1080,default_kind:'video',share_mode:'quick'};
  const url='https://example.org/v?id=54&x=24';
  const calls=quickStart('?quick=1&url='+encodeURIComponent(url), Buffer.from(JSON.stringify(pref)).toString('base64'));
  assert.deepEqual(calls,[['theme','classic'],'remove',['share',[url],pref]]);
});
test('missing preference snapshot still opens links in order without a settings request', () => {
  const urls=['https://example.org/v','https://example.net/w'];
  const calls=quickStart('?quick=1&urls='+encodeURIComponent(urls.join('\n')),'');
  assert.deepEqual(calls,[['theme','neon'],'remove',['share',urls,null]]);
});

test('instant share switch reads native state and sends separate enable/disable requests', async () => {
  const src = fs.readFileSync('static/app.js','utf8').split('const instantShareSwitch =')[1].split('async function loadSettingsView()')[0];
  const calls = [];
  const dom = {
    value: 'false', disabled: true,
    getAttribute() { return this.value; },
    setAttribute(key, value) { assert.equal(key, 'aria-checked'); this.value = value; }
  };
  const self = {
    $: () => dom, NATIVE: true, toast: () => {},
    api: async (path, opts) => {
      calls.push([path,opts ? opts.body.enabled : null]);
      return { enabled: opts?.body.enabled ?? false };
    }
  };
  vm.runInNewContext('const instantShareSwitch =' + src + '; this.readShareSwitch = loadInstantShare;', self);
  await self.readShareSwitch();
  assert.equal(dom.value,'false');
  await dom.onclick();
  assert.equal(dom.value,'true');
  await dom.onclick();
  assert.equal(dom.value,'false');
  assert.equal(dom.disabled,false);
  assert.deepEqual(calls,[['/api/settings/instant-share',null],['/api/settings/instant-share',true],['/api/settings/instant-share',false]]);
});
