const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const source = fs.readFileSync(path.join(__dirname, '..', 'dist', 'sayfill.js'), 'utf8');

// Minimal DOM and speech engine: enough to drive the widget without a browser.
function load(specs, data = {}, browserLanguage = 'en-IN') {
  const sessions = [], listeners = {}, nodes = [], timers = new Map();
  let nextTimer = 0;
  class Element {
    constructor(type, id = '') { Object.assign(this, { type, id, value: '', style: {}, on: {}, classList: { add() {}, remove() {} } }); }
    matches(selector) { return !selector.startsWith('[data-sayfill-ignore]'); }
    closest() { return null; }
    append(...added) { nodes.push(...added); }
    addEventListener(name, handler) { this.on[name] = handler; }
    removeEventListener() {}
    setAttribute() {}
    getAttribute() { return null; }
    attachShadow() { return new Element(); }
    contains() { return false; }
    remove() {}
    dispatchEvent() {}
    focus() { listeners.focusin({ target: this }); }
    getBoundingClientRect() { return { width: 1, height: 1, top: 0, right: 0 }; }
  }
  class Input extends Element {}
  const fields = specs.map(([id, type = 'text']) => new Input(type, id));
  const document = {
    readyState: 'complete', body: new Element(), currentScript: { dataset: data },
    createElement: () => new Element('button'),
    querySelectorAll: () => fields.filter(field => field.type !== 'password'),
    contains: () => true,
    addEventListener: (name, handler) => { listeners[name] = handler; },
    removeEventListener() {},
  };
  const window = {
    innerWidth: 800, innerHeight: 600, navigator: { language: browserLanguage },
    addEventListener() {}, removeEventListener() {},
    SpeechRecognition: class {
      constructor() { sessions.push(this); }
      start() { this.onstart(); }
      stop() {}
      abort() { this.aborted = true; }
    },
  };
  vm.runInNewContext(source, {
    window, document, Element, HTMLInputElement: Input, HTMLTextAreaElement: class {},
    Event: class {}, MutationObserver: class { observe() {} disconnect() {} },
    setTimeout: handler => { timers.set(++nextTimer, handler); return nextTimer; },
    clearTimeout: id => timers.delete(id),
  });
  return {
    fields, sessions, api: window.Sayfill,
    focus: field => field.focus(),
    tapMic: () => nodes.find(node => node.className === 'mic').on.click(),
    say: (text, session = sessions.at(-1)) => session.onresult?.({ resultIndex: 0, results: [Object.assign([{ transcript: text }], { isFinal: true })] }),
    pause: () => { const due = [...timers.values()]; timers.clear(); due.forEach(handler => handler()); },
  };
}

test('running dictation follows focus and stops on protected fields', () => {
  const page = load([['a'], ['b'], ['secret', 'password']]);
  const [a, b, secret] = page.fields;
  page.focus(a); page.tapMic(); page.say('first');
  page.focus(b);
  page.say('late', page.sessions[0]); page.say('second');
  assert.ok(page.sessions[0].aborted);
  assert.deepEqual([a.value, b.value], ['first', 'second']);
  page.focus(secret); page.focus(a);
  assert.equal(page.sessions.length, 2);
  assert.equal(secret.value, '');
});

test('guided mode moves to the next empty field after a pause', () => {
  const page = load([['a'], ['b'], ['c']], { sayfillMode: 'guided' });
  const [a, b, c] = page.fields;
  b.value = 'kept';
  page.focus(a); page.tapMic(); page.say('one'); page.pause();
  page.say('three'); page.pause();
  assert.deepEqual([a.value, b.value, c.value], ['one', 'kept', 'three']);
  assert.equal(page.sessions.length, 2);
});

test('labels mode splits one sentence into fields in several languages', () => {
  const fill = (language, sentence) => {
    const page = load([['fullname'], ['city'], ['email', 'email']], { sayfillMode: 'labels', sayfillLang: language });
    page.focus(page.fields[0]); page.tapMic(); page.say(sentence);
    return page.fields.map(field => field.value);
  };
  assert.deepEqual(fill('en', 'my name is Asha and my city Pune email asha at example dot com'), ['Asha', 'Pune', 'asha@example.com']);
  assert.deepEqual(fill('te', 'పేరు షహేన్షా ఊరు కావలి'), ['షహేన్షా', 'కావలి', '']);
  assert.deepEqual(fill('es', 'nombre Ana y ciudad Lima'), ['Ana', 'Lima', '']);
  assert.deepEqual(fill('zh', '名字是张伟城市北京'), ['张伟', '北京', '']);
  assert.deepEqual(fill('en', 'just some words'), ['just some words', '', '']);
});

test('field types limit where the widget attaches', () => {
  const page = load([['name'], ['email', 'email'], ['phone', 'tel']], { sayfillTypes: 'email,tel' });
  assert.deepEqual([...page.api.fieldTypes.map(([id]) => id)], ['text', 'search', 'email', 'tel', 'url', 'textarea', 'contenteditable']);
  page.focus(page.fields[0]);
  assert.equal(page.sessions.length, 0);
  page.focus(page.fields[1]); page.tapMic(); page.say('asha@example.com');
  assert.equal(page.fields[1].value, 'asha@example.com');
  page.focus(page.fields[2]); page.tapMic(); page.say('9876543210');
  assert.equal(page.fields[2].value, '9876543210');
});

test('offline engine is opt-in and lists every language', () => {
  const page = load([['a']], { sayfillEngine: 'tinyasr' });
  assert.equal(page.api.engine, 'tinyasr');
  assert.equal(page.api.tinyasrSupported, false);
  assert.equal(page.api.tinyasrLanguages.length, page.api.allLanguages.length);
  const errors = [];
  page.api.init({ engine: 'tinyasr', onError: code => errors.push(code) });
  page.focus(page.fields[0]); page.tapMic();
  assert.deepEqual(errors, ['unsupported']);
  page.api.init({});
  assert.equal(page.api.engine, 'browser');
});

test('only enabled languages are offered and the browser language is preferred', () => {
  const some = load([['a']], { sayfillLanguages: 'en, te,es,nope' }, 'te-IN').api;
  assert.deepEqual([...some.languages.map(([id]) => id)], ['en-US', 'te-IN', 'es-ES']);
  assert.equal(some.language, 'te-IN');
  const all = load([['a']], {}, 'en-GB').api;
  assert.equal(all.language, 'en-GB');
  assert.ok(all.languages.length > 70);
});
