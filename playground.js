(function () {
  'use strict';

  const VERSION = '0.4.0';
  const SRI = 'sha384-k8hCczgmAuCP71aRqZApqxCh7uWUvwHuyqdvz1gn8LFvfBX7+uVm9BAw0Vo2U9Xi';
  const $ = id => document.getElementById(id);
  const API = window.Sayfill;
  let activeTab = 'simple';
  let configTimer = null;

  // ---------- Shared helpers ----------
  function escapeHtml(value) {
    return String(value).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  }
  function escapeAttr(value) {
    return String(value).replace(/&/g, '&amp;').replace(/"/g, '&quot;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  }
  function attrLine(name, value) {
    const text = String(value);
    if (text.includes('"') && !text.includes("'")) {
      return `${name}='${text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')}'`;
    }
    return `${name}="${escapeAttr(text)}"`;
  }
  function validSelector(value) {
    if (!value) return true;
    try { document.createDocumentFragment().querySelector(value); return true; } catch (e) { return false; }
  }
  function keyNorm(value) {
    return String(value || '').toLowerCase().replace(/[^a-z0-9]+/g, '');
  }
  function labelOf(el) {
    return (el.labels && el.labels[0] ? el.labels[0].textContent : '').replace(/[*:]/g, '').trim();
  }

  // ---------- Simple tab ----------
  const ALL_LANGS = (API && API.allLanguages ? API.allLanguages : [['en-US', 'English']]).map(([value, name]) => {
    let english = '';
    try { english = new Intl.DisplayNames(['en'], { type: 'language' }).of(String(value).split('-')[0]) || ''; } catch (e) {}
    return { value, name, search: `${name} ${english} ${value}`.toLowerCase() };
  });
  const TYPES = API && API.fieldTypes ? API.fieldTypes.map(([value, label]) => ({ value, label })) : [
    ['text', 'Text'], ['search', 'Search'], ['email', 'Email'], ['tel', 'Phone'], ['url', 'URL'], ['textarea', 'Textarea'], ['contenteditable', 'Editable text']
  ].map(([value, label]) => ({ value, label }));
  const selectedLangs = new Set(ALL_LANGS.map(l => l.value));
  const selectedTypes = new Set(TYPES.map(t => t.value));

  function allLangsSelected() { return selectedLangs.size === ALL_LANGS.length; }
  function allTypesSelected() { return selectedTypes.size === TYPES.length; }

  function selectedLangList() {
    return ALL_LANGS.filter(l => selectedLangs.has(l.value));
  }
  function selectedTypeList() {
    return TYPES.filter(t => selectedTypes.has(t.value));
  }

  function renderLangList() {
    $('pgLangList').innerHTML = ALL_LANGS.map(l =>
      `<label data-search="${escapeAttr(l.search)}"><input type="checkbox" value="${escapeAttr(l.value)}"${selectedLangs.has(l.value) ? ' checked' : ''}><span>${escapeHtml(l.name)}</span></label>`
    ).join('');
    $('pgLangCount').textContent = `${selectedLangs.size} of ${ALL_LANGS.length}`;
  }

  function renderTypes() {
    $('pgFieldTypes').innerHTML = TYPES.map(t =>
      `<label><input type="checkbox" value="${escapeAttr(t.value)}"${selectedTypes.has(t.value) ? ' checked' : ''}><span>${escapeHtml(t.label)}</span></label>`
    ).join('');
    $('pgTypeCount').textContent = allTypesSelected() ? 'All' : `${selectedTypes.size} of ${TYPES.length}`;
  }

  function refreshLanguageSelect() {
    const current = $('pgLanguage').value;
    const options = ['<option value="">Auto (browser language)</option>'].concat(
      selectedLangList().map(l => `<option value="${escapeAttr(l.value)}">${escapeHtml(l.name)}</option>`)
    );
    $('pgLanguage').innerHTML = options.join('');
    $('pgLanguage').value = selectedLangs.has(current) ? current : '';
  }

  function filterLanguages() {
    const q = $('pgLangSearch').value.trim().toLowerCase();
    $('pgLangList').querySelectorAll('label').forEach(label => {
      label.classList.toggle('hidden', !!q && !label.dataset.search.includes(q));
    });
  }

  function showConfigError(message) {
    $('pgConfigError').textContent = message || '';
  }

  function readConfig() {
    const selector = $('pgSelector').value.trim();
    const exclude = $('pgExclude').value.trim();
    if (!selectedLangs.size) return { valid: false, error: 'Pick at least one language.' };
    if (!selectedTypes.size) return { valid: false, error: 'Pick at least one field type.' };
    if (!validSelector(selector)) return { valid: false, error: 'Invalid CSS selector in “Only these fields”.', selectorInvalid: true };
    if (!validSelector(exclude)) return { valid: false, error: 'Invalid CSS selector in “Exclude fields”.', excludeInvalid: true };
    const rawPause = parseInt($('pgPauseMs').value, 10);
    const pauseMs = Number.isFinite(rawPause) ? Math.max(300, Math.min(10000, rawPause)) : 2000;
    const langs = allLangsSelected() ? null : selectedLangList().map(l => l.value);
    const types = allTypesSelected() ? null : selectedTypeList().map(t => t.value);
    return {
      valid: true,
      mode: $('pgMode').value,
      engine: $('pgEngine').value,
      showPicker: $('pgShowPicker').checked,
      language: $('pgLanguage').value,
      languages: langs,
      selector,
      exclude,
      types,
      pauseMs,
      observe: $('pgObserve').checked
    };
  }

  function markSelectorErrors(cfg) {
    $('pgSelector').classList.toggle('pg-invalid', !!(cfg && cfg.selectorInvalid));
    $('pgExclude').classList.toggle('pg-invalid', !!(cfg && cfg.excludeInvalid));
  }

  function modeLabel(mode) {
    return mode === 'guided' ? 'Guided: next field after a pause' : mode === 'labels' ? 'One sentence: "name Asha city Pune subject admission"' : 'One field at a time';
  }
  function engineLabel(engine) {
    return engine === 'tinyasr' ? 'TinyASR offline (downloads model on first use)' : engine === 'auto' ? 'Auto: browser speech, fallback TinyASR offline' : 'Browser Web Speech API (default)';
  }

  function buildAttrs(cfg, opts) {
    const attrs = [];
    const options = opts || {};
    const mode = options.mode || cfg.mode;
    if (mode !== 'field') attrs.push(attrLine('data-sayfill-mode', mode));
    if (options.formExtract) {
      attrs.push(attrLine('data-sayfill-extract', options.formExtract));
      if (options.formExtract === 'local') {
        attrs.push(attrLine('data-sayfill-model', options.model));
        attrs.push(attrLine('data-sayfill-model-host', options.modelHost));
        attrs.push(attrLine('data-sayfill-model-dtype', 'q4'));
      }
    }
    if (cfg.engine !== 'browser') attrs.push(attrLine('data-sayfill-engine', cfg.engine));
    if (cfg.languages) attrs.push(attrLine('data-sayfill-languages', cfg.languages.join(',')));
    if (cfg.language) attrs.push(attrLine('data-sayfill-lang', cfg.language));
    if (!cfg.showPicker) attrs.push(attrLine('data-sayfill-picker', 'false'));
    if (mode !== 'form' && cfg.pauseMs !== 2000) attrs.push(attrLine('data-sayfill-pause-ms', String(cfg.pauseMs)));
    if (!cfg.observe) attrs.push(attrLine('data-sayfill-observe', 'false'));
    if (cfg.selector) attrs.push(attrLine('data-sayfill-selector', cfg.selector));
    if (cfg.exclude) attrs.push(attrLine('data-sayfill-exclude', cfg.exclude));
    if (cfg.types) attrs.push(attrLine('data-sayfill-types', cfg.types.join(',')));
    return attrs;
  }

  function buildScriptTag(cfg, comment, opts) {
    const lines = [];
    if (comment) lines.push(`<!-- ${comment.replace(/--/g, '-')} -->`);
    lines.push(`<script src="https://cdn.jsdelivr.net/npm/sayfill@${VERSION}/dist/sayfill.js"`);
    lines.push(`  integrity="${SRI}"`);
    lines.push('  crossorigin="anonymous"');
    for (const attr of buildAttrs(cfg, opts)) lines.push(`  ${attr}`);
    lines.push('  defer></script>');
    return lines.join('\n');
  }

  function updateDeveloperCode(cfg) {
    $('pgDevScript').textContent = buildScriptTag(cfg);
    updateExpDevScript();
  }

  function updateExtensionSummary(cfg) {
    const langs = selectedLangList();
    const types = selectedTypeList();
    const rows = [
      ['Enable Sayfill on all websites', 'On'],
      ['Speech engine', engineLabel(cfg.engine)],
      ['Fill mode', modeLabel(cfg.mode)],
      ['Show language picker on the page', cfg.showPicker ? 'On' : 'Off'],
      ['Languages in the picker', cfg.languages ? `${langs.length} selected: ${langs.map(l => l.name).join(', ')}` : `All (${ALL_LANGS.length})`],
      ['Default language', cfg.language ? `${(ALL_LANGS.find(l => l.value === cfg.language) || {}).name || cfg.language} (${cfg.language})` : 'Auto (browser language)'],
      ['Fields to enable', cfg.types ? `${types.length} of ${TYPES.length}: ${types.map(t => t.label).join(', ')}` : `All (${TYPES.length})`],
      ['This site CSS selector', cfg.selector || 'Leave empty — use all enabled field types'],
      ['Pause Sayfill on this site', 'Use the popup toggle when needed']
    ];
    if (cfg.exclude) rows.push(['Exclude selector', `${cfg.exclude} — the extension popup has no exclude field; use data-sayfill-ignore or narrow the site selector.`]);
    if (cfg.pauseMs !== 2000) rows.push(['Guided pause', `${cfg.pauseMs} ms (custom script only; the extension uses 2000 ms).`]);
    if (!cfg.observe) rows.push(['Detect dynamic fields', 'Off in custom script only; the extension always detects new fields.']);
    const dl = $('pgExtList');
    dl.innerHTML = '';
    for (const [label, value] of rows) {
      const dt = document.createElement('dt');
      dt.textContent = label;
      const dd = document.createElement('dd');
      dd.textContent = value;
      dl.append(dt, dd);
    }
    $('pgExtSummary').textContent = rows.map(([label, value]) => `${label}: ${value}`).join('\n');
  }

  function widgetOptions(cfg) {
    const options = {
      fillMode: cfg.mode,
      engine: cfg.engine,
      showLanguagePicker: cfg.showPicker,
      pauseMs: cfg.pauseMs,
      observe: cfg.observe
    };
    if (cfg.language) options.language = cfg.language;
    if (cfg.languages) options.languages = cfg.languages;
    if (cfg.selector) options.selector = cfg.selector;
    if (cfg.exclude) options.exclude = cfg.exclude;
    if (cfg.types) options.types = cfg.types;
    return options;
  }

  function updateEngineState() {
    $('pgEngineState').textContent = (API && API.supported ? 'Browser recognition available' : 'Browser recognition unavailable') +
      (API && API.tinyasrSupported ? ' · Offline engine supported' : '');
  }

  function initWidget(cfg) {
    if (!API || activeTab !== 'simple') return;
    try {
      API.init(widgetOptions(cfg));
    } catch (err) {
      showConfigError(err && err.message ? err.message : 'Could not initialize widget.');
    }
  }

  function applyConfigChange() {
    const cfg = readConfig();
    markSelectorErrors(cfg);
    showConfigError(cfg.valid ? '' : cfg.error);
    if (!cfg.valid) return;
    updateDeveloperCode(cfg);
    updateExtensionSummary(cfg);
    initWidget(cfg);
    updateExpDevScript();
  }

  function scheduleConfigChange(delay) {
    clearTimeout(configTimer);
    configTimer = setTimeout(applyConfigChange, delay == null ? 40 : delay);
  }

  function bindSimpleTab() {
    renderLangList();
    renderTypes();
    refreshLanguageSelect();

    $('pgMode').addEventListener('change', applyConfigChange);
    $('pgEngine').addEventListener('change', applyConfigChange);
    $('pgShowPicker').addEventListener('change', applyConfigChange);
    $('pgLanguage').addEventListener('change', applyConfigChange);
    $('pgPauseMs').addEventListener('change', applyConfigChange);
    $('pgObserve').addEventListener('change', applyConfigChange);
    $('pgSelector').addEventListener('input', () => scheduleConfigChange(180));
    $('pgExclude').addEventListener('input', () => scheduleConfigChange(180));

    $('pgLangList').addEventListener('change', event => {
      const input = event.target.closest('input[type="checkbox"]');
      if (!input) return;
      if (input.checked) selectedLangs.add(input.value); else selectedLangs.delete(input.value);
      $('pgLangCount').textContent = `${selectedLangs.size} of ${ALL_LANGS.length}`;
      refreshLanguageSelect();
      applyConfigChange();
    });
    $('pgLangSearch').addEventListener('input', filterLanguages);
    $('pgLangAll').addEventListener('click', () => {
      ALL_LANGS.forEach(l => selectedLangs.add(l.value));
      renderLangList();
      refreshLanguageSelect();
      applyConfigChange();
    });
    $('pgLangNone').addEventListener('click', () => {
      selectedLangs.clear();
      renderLangList();
      refreshLanguageSelect();
      applyConfigChange();
    });

    $('pgFieldTypes').addEventListener('change', event => {
      const input = event.target.closest('input[type="checkbox"]');
      if (!input) return;
      if (input.checked) {
        selectedTypes.add(input.value);
      } else {
        selectedTypes.delete(input.value);
        if (!selectedTypes.size) {
          selectedTypes.add(input.value);
          input.checked = true;
          showConfigError('Pick at least one field type.');
          return;
        }
      }
      $('pgTypeCount').textContent = allTypesSelected() ? 'All' : `${selectedTypes.size} of ${TYPES.length}`;
      applyConfigChange();
    });

    $('pgReviewBtn').addEventListener('click', () => {
      const ids = ['fullname', 'city', 'subject', 'msg', 'email'];
      $('pgDemoResult').textContent = ids.map(id => `${id}: ${$(id).value || '(empty)'}`).join(' | ');
    });
    $('pgResetBtn').addEventListener('click', () => {
      $('pgForm').reset();
      ['fullname', 'city', 'subject', 'msg', 'email', 'pgPass', 'pgIgnore'].forEach(id => {
        $(id).value = '';
        $(id).dispatchEvent(new Event('input', { bubbles: true }));
      });
      $('pgDemoResult').textContent = 'Cleared.';
    });
  }

  // ---------- Advanced - experimental tab ----------
  const expForm = $('expForm');
  const expFields = () => [...expForm.querySelectorAll('input, textarea, select')];
  const expTranscript = () => $('expTranscript').value.trim();
  let expMethod = 'rules';
  let expSelectedMethodText = 'Rule-based (no AI)';
  let transformersPromise = null;
  const modelCache = new Map();
  const BUILTIN_OPTS = { expectedInputs: [{ type: 'text', languages: ['en'] }], expectedOutputs: [{ type: 'text', languages: ['en'] }] };

  function expSnapshot() {
    return Object.fromEntries(expFields().map(el => [el.id, el.value]));
  }
  function markExpFilled() {
    expFields().forEach(el => el.classList.toggle('pg-filled', el.value !== ''));
  }
  function resetExpForm() {
    expForm.reset();
    expFields().forEach(el => {
      el.value = '';
      el.classList.remove('pg-filled');
    });
    $('expDemoResult').textContent = '';
  }
  function updateExpDemoResult(label) {
    $('expDemoResult').textContent = `${label}: ${JSON.stringify(expSnapshot())}`;
  }

  function updateExpDevScript() {
    if (!$('pgExpDevScript')) return;
    const cfg = readConfig();
    if (!cfg || !cfg.valid) return;
    const extract = expMethod === 'local' ? 'local' : expMethod === 'builtin' ? 'builtin' : 'rules';
    const opts = { mode: 'form', formExtract: extract };
    if (extract === 'local') {
      opts.model = $('expModelId').value.trim() || $('expModelSelect').value;
      opts.modelHost = $('expModelHost').value.trim() || 'https://www.modelscope.cn/models/';
    }
    $('pgExpDevScript').textContent = buildScriptTag(cfg, `Advanced - experimental selection: ${expSelectedMethodText}`, opts);
    $('pgExpSelection').textContent = `Selected in Advanced - experimental: ${expSelectedMethodText}. The script tag above works with Sayfill v0.4.0 — focus a field, speak the whole sentence, then tap ■ to fill the form.`;
  }

  function showMethodPane(method) {
    document.querySelectorAll('[data-method-tab]').forEach(tab => {
      const active = tab.dataset.methodTab === method;
      tab.classList.toggle('active', active);
      tab.setAttribute('aria-selected', active ? 'true' : 'false');
    });
    document.querySelectorAll('[data-method-pane]').forEach(pane => {
      pane.hidden = pane.dataset.methodPane !== method;
    });
  }

  function selectExpMethod(method, label) {
    expMethod = method;
    expSelectedMethodText = label;
    showMethodPane(method);
    updateExpDevScript();
  }

  function expSchema() {
    return expFields().map(el => {
      const item = { id: el.id, label: labelOf(el), type: el.tagName === 'SELECT' ? 'select' : el.type || 'textarea' };
      if (el.autocomplete) item.autocomplete = el.autocomplete;
      if (el.tagName === 'SELECT') item.options = [...el.options].filter(o => o.value).map(o => ({ value: o.value, label: o.textContent.trim() }));
      return item;
    });
  }

  function buildExpPrompt(spoken) {
    const schema = expSchema();
    const keys = schema.map(f => f.id).join(', ');
    const selectHints = schema.filter(f => f.type === 'select' && f.options)
      .map(f => `${f.id}=${f.options.map(o => o.value).join('|')}`).join('; ');
    return `Sentence: ${spoken}
Output JSON with exactly these keys: ${keys}. Use "" when a field is not explicitly mentioned.${selectHints ? ` For selects use one of: ${selectHints}.` : ''}
Rules: strip filler phrases like "my name is" or "I live in"; phone digits only, keep a leading + if spoken; do not invent or guess values; do not copy the application request into message unless a separate message is explicitly dictated.
Reply with raw JSON only, no markdown and no explanation.`;
  }

  function parseJsonLoose(raw) {
    const text = String(raw || '').trim().replace(/^```(?:json)?\s*/i, '').replace(/```$/i, '').trim();
    const attempt = value => {
      try { return JSON.parse(value); } catch (e) {}
      const repaired = value.replace(/:\s*"{3,}\s*(?=[,}])/g, ': ""').replace(/,\s*([}\]])/g, '$1');
      try { return JSON.parse(repaired); } catch (e) {}
      return null;
    };
    let parsed = attempt(text);
    if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) return parsed;
    const start = text.indexOf('{');
    const end = text.lastIndexOf('}');
    if (start >= 0 && end > start) {
      parsed = attempt(text.slice(start, end + 1));
      if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) return parsed;
    }
    throw new Error('Model did not return valid JSON');
  }

  function applyModelData(data) {
    const flat = {};
    for (const [key, value] of Object.entries(data || {})) flat[keyNorm(key)] = value;
    const filled = {};
    const skipped = [];
    const transcript = expTranscript();
    for (const el of expFields()) {
      let value = data[el.id];
      if (value == null) value = data[Object.keys(data).find(k => keyNorm(k) === keyNorm(el.id))];
      if (value == null) value = flat[keyNorm(el.id)];
      if (value == null) value = flat[keyNorm(labelOf(el))];
      if (Array.isArray(value)) value = value[0];
      value = value == null ? '' : String(value).trim();
      if (el.tagName === 'SELECT') {
        const option = window.SayfillFreeflow.matchOption(el, value, transcript);
        value = option ? option.value : '';
      }
      if (el.type === 'tel' && value) value = value.replace(/[^\d+]/g, '').replace(/(?!^)\+/g, '');
      if (el.type === 'email' && value) {
        if (/\s+at\s+|\s+dot\s+/i.test(value)) value = value.replace(/\s+at\s+/i, '@').replace(/\s+dot\s+/gi, '.').replace(/\s+/g, '');
        if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value)) value = '';
      }
      if (value) {
        window.SayfillFreeflow.setValue(el, value);
        filled[el.id] = value;
      } else skipped.push(el.id);
    }
    markExpFilled();
    return { filled, skipped, values: expSnapshot() };
  }

  function generatedTextFrom(output) {
    const row = Array.isArray(output) ? output[0] : output;
    const gen = row && row.generated_text;
    if (Array.isArray(gen)) {
      const last = gen[gen.length - 1];
      if (last && typeof last === 'object' && 'content' in last) return String(last.content || '');
      return gen.map(m => typeof m === 'string' ? m : (m && m.content ? m.content : '')).join('');
    }
    if (gen && typeof gen === 'object' && 'content' in gen) return String(gen.content || '');
    return String(gen == null ? '' : gen);
  }

  function bindExperimentalTab() {
    const sampleTranscript = $('expTranscript').value;
    $('expTranscript').addEventListener('focus', () => {
      if ($('expTranscript').value === sampleTranscript) $('expTranscript').select();
    });
    document.querySelectorAll('[data-method-tab]').forEach(tab => {
      tab.addEventListener('click', () => {
        const method = tab.dataset.methodTab;
        if (method === 'rules') selectExpMethod('rules', 'Rule-based (no AI)');
        else if (method === 'local') selectExpMethod('local', `Transformers.js local model (${($('expModelId').value || $('expModelSelect').value || '').split('/').pop()})`);
        else selectExpMethod('builtin', 'Browser built-in LanguageModel');
      });
    });
    $('expTranscript').addEventListener('input', () => { $('expDemoResult').textContent = ''; });
    $('expResetBtn').addEventListener('click', resetExpForm);
    $('expModelSelect').addEventListener('change', event => {
      $('expModelId').value = event.target.value;
      selectExpMethod('local', `Transformers.js local model (${event.target.value.split('/').pop()})`);
    });
    $('expModelId').addEventListener('input', () => {
      selectExpMethod('local', `Transformers.js local model (${($('expModelId').value || '').split('/').pop()})`);
    });
    $('expModelHost').addEventListener('input', updateExpDevScript);

    $('expRunRules').addEventListener('click', () => {
      resetExpForm();
      selectExpMethod('rules', 'Rule-based (no AI)');
      const out = window.SayfillFreeflow.extract(expForm, expTranscript());
      markExpFilled();
      $('expRulesStatus').className = 'pg-status pg-ok';
      $('expRulesStatus').textContent = `Filled ${out.filled.length} field(s) with no AI model.`;
      $('expRulesOut').textContent = JSON.stringify({ ...out, values: expSnapshot() }, null, 2);
      updateExpDemoResult('Rules result');
    });

    $('expRunLocal').addEventListener('click', runLocalModel);
    $('expCheckBuiltin').addEventListener('click', () => refreshBuiltinStatus(true));
    $('expRunBuiltin').addEventListener('click', runBuiltinModel);
  }

  async function loadTransformers() {
    if (!transformersPromise) {
      transformersPromise = import('https://cdn.jsdelivr.net/npm/@huggingface/transformers@4.4.0/+esm');
    }
    return transformersPromise;
  }

  async function runLocalModel() {
    const button = $('expRunLocal');
    const status = $('expLocalStatus');
    const out = $('expLocalOut');
    const progress = $('expModelProgress');
    const modelId = $('expModelId').value.trim() || $('expModelSelect').value;
    let host = $('expModelHost').value.trim() || 'https://www.modelscope.cn/models/';
    if (!host.endsWith('/')) host += '/';
    selectExpMethod('local', `Transformers.js local model (${modelId.split('/').pop()})`);
    button.disabled = true;
    status.className = 'pg-status';
    status.textContent = 'Loading Transformers.js from jsDelivr…';
    out.textContent = 'Working…';
    progress.value = 0;
    try {
      const tf = await loadTransformers();
      tf.env.remoteHost = host;
      tf.env.remotePathTemplate = '{model}/resolve/{revision}/';
      tf.env.allowLocalModels = false;
      tf.env.useBrowserCache = true;
      const hasGpu = !!(navigator.gpu && await navigator.gpu.requestAdapter());
      const device = hasGpu ? 'webgpu' : 'wasm';
      const dtype = 'q4';
      const cacheKey = `${modelId}|${device}|${dtype}|${host}`;
      let generator = modelCache.get(cacheKey);
      if (!generator) {
        status.textContent = `Downloading/loading ${modelId} on ${device} (${dtype}). First run may take a few minutes; cached for later.`;
        generator = await tf.pipeline('text-generation', modelId, {
          device,
          dtype,
          progress_callback: p => {
            if (p && p.status === 'progress' && p.total) {
              const pct = Math.round((p.loaded / p.total) * 100);
              progress.value = pct;
              const mb = n => (n / 1048576).toFixed(1);
              status.textContent = `Downloading ${p.file || 'model'} — ${pct}% (${mb(p.loaded)} / ${mb(p.total)} MB)`;
            } else if (p && p.status === 'ready') {
              status.textContent = 'Model loaded. Running inference…';
            }
          }
        });
        modelCache.set(cacheKey, generator);
      }
      progress.value = 100;
      status.textContent = `Running inference on ${device} (${dtype})…`;
      const start = performance.now();
      const messages = [
        { role: 'system', content: 'You turn spoken sentences into JSON for a form. Output raw JSON only. Never add explanations.' },
        { role: 'user', content: buildExpPrompt(expTranscript()) }
      ];
      const output = await generator(messages, { max_new_tokens: 180, do_sample: false });
      const ms = Math.round(performance.now() - start);
      const raw = generatedTextFrom(output);
      let parsed;
      try {
        parsed = parseJsonLoose(raw);
      } catch (err) {
        out.textContent = `Raw model output:\n${raw || '(empty)'}\n\nParse error: ${err.message}`;
        status.className = 'pg-status pg-err';
        status.textContent = `Inference finished in ${ms} ms, but JSON parsing failed.`;
        return;
      }
      resetExpForm();
      const applied = applyModelData(parsed);
      status.className = 'pg-status pg-ok';
      status.textContent = `Done in ${ms} ms on ${device} (${dtype}).`;
      out.textContent = `Parsed JSON:\n${JSON.stringify(parsed, null, 2)}\n\nApplied:\n${JSON.stringify(applied, null, 2)}`;
      updateExpDemoResult('Local model result');
    } catch (err) {
      console.error(err);
      status.className = 'pg-status pg-err';
      status.textContent = `Local model error: ${err && err.message ? err.message : err}\nCheck the model host; some networks block huggingface.co.`;
      out.textContent = String(err && err.stack ? err.stack : err);
    } finally {
      button.disabled = false;
    }
  }

  function builtinCandidates() {
    const list = [];
    if (typeof LanguageModel !== 'undefined') list.push({ name: 'LanguageModel', api: LanguageModel, modern: true });
    if (typeof window.ai !== 'undefined' && window.ai && window.ai.languageModel) list.push({ name: 'ai.languageModel', api: window.ai.languageModel, modern: false });
    return list;
  }

  async function builtinAvailability(candidate) {
    const api = candidate.api;
    if (typeof api.availability === 'function') {
      try { return await api.availability(BUILTIN_OPTS); } catch (e) {
        try { return await api.availability(); } catch (e2) { throw e2; }
      }
    }
    if (typeof api.capabilities === 'function') {
      const caps = await api.capabilities();
      return caps.available || caps.availability || JSON.stringify(caps);
    }
    return 'unknown';
  }

  let diagBase = null;
  function renderDiagnostics(availabilityText) {
    if (!diagBase) return;
    const data = Object.assign({}, diagBase);
    if (availabilityText) data.builtinStatus = availabilityText;
    $('pgDiag').textContent = JSON.stringify(data, null, 2);
  }

  async function refreshBuiltinStatus(show) {
    const status = $('expBuiltinStatus');
    const candidates = builtinCandidates();
    if (!candidates.length) {
      if (show) {
        status.className = 'pg-status pg-err';
        status.textContent = 'No built-in LanguageModel API detected. Use Chrome or Edge on a supported device/browser version.';
      }
      renderDiagnostics('not detected');
      return null;
    }
    const lines = [];
    let first = null;
    let firstAvail = '';
    for (const candidate of candidates) {
      try {
        const avail = await builtinAvailability(candidate);
        lines.push(`${candidate.name}: ${avail}`);
        if (!first) { first = candidate; firstAvail = String(avail); }
      } catch (err) {
        lines.push(`${candidate.name}: error (${err && err.message ? err.message : err})`);
        if (!first) { first = candidate; firstAvail = 'error'; }
      }
    }
    if (show) {
      status.className = 'pg-status';
      status.textContent = lines.join('\n');
    }
    renderDiagnostics(lines.join(' | '));
    return { candidate: first, availability: firstAvail, lines: lines.join('\n') };
  }

  function createBuiltinSession(candidate, monitor) {
    const api = candidate.api;
    const opts = Object.assign({}, BUILTIN_OPTS, { monitor });
    return api.create(opts).catch(() => api.create({ monitor }));
  }

  async function runBuiltinModel() {
    const button = $('expRunBuiltin');
    const status = $('expBuiltinStatus');
    const out = $('expBuiltinOut');
    selectExpMethod('builtin', 'Browser built-in LanguageModel');
    button.disabled = true;
    status.className = 'pg-status';
    status.textContent = 'Checking built-in model…';
    out.textContent = 'Working…';
    let session;
    try {
      const info = await refreshBuiltinStatus(true);
      if (!info) return;
      const availability = String(info.availability).toLowerCase();
      if (availability.includes('unavailable')) {
        status.className = 'pg-status pg-err';
        status.textContent = `Browser built-in LanguageModel is unavailable (${info.availability}). See the Chrome/Edge enablement instructions above; hardware, browser version, On-device AI settings, and enterprise policy can all affect availability.`;
        out.textContent = 'Not run.';
        return;
      }
      status.textContent = `Preparing built-in model (${info.availability})…`;
      session = await createBuiltinSession(info.candidate, monitor => {
        if (monitor && monitor.addEventListener) {
          monitor.addEventListener('downloadprogress', event => {
            const loaded = event && typeof event.loaded === 'number' ? event.loaded : 0;
            const total = event && typeof event.total === 'number' ? event.total : 0;
            const pct = total ? Math.round((loaded / total) * 100) : Math.round(loaded * 100);
            status.textContent = `Preparing built-in model${pct ? ' — ' + pct + '%' : '…'}`;
          });
        }
      });
      status.textContent = 'Running built-in model…';
      const start = performance.now();
      const prompt = `You turn spoken sentences into JSON for a form. Output raw JSON only. Never add explanations.\n\n${buildExpPrompt(expTranscript())}`;
      const raw = await session.prompt(prompt);
      const ms = Math.round(performance.now() - start);
      try { if (session.destroy) session.destroy(); } catch (e) {}
      session = null;
      let parsed;
      try {
        parsed = parseJsonLoose(raw);
      } catch (err) {
        out.textContent = `Raw model output:\n${raw}\n\nParse error: ${err.message}`;
        status.className = 'pg-status pg-err';
        status.textContent = `Model responded in ${ms} ms, but JSON parsing failed.`;
        return;
      }
      resetExpForm();
      const applied = applyModelData(parsed);
      status.className = 'pg-status pg-ok';
      status.textContent = `Done in ${ms} ms with ${info.candidate.name}.`;
      out.textContent = `Parsed JSON:\n${JSON.stringify(parsed, null, 2)}\n\nApplied:\n${JSON.stringify(applied, null, 2)}`;
      updateExpDemoResult('Built-in model result');
    } catch (err) {
      console.error(err);
      status.className = 'pg-status pg-err';
      status.textContent = `Built-in model error: ${err && err.message ? err.message : err}`;
      out.textContent = String(err && err.stack ? err.stack : err);
    } finally {
      if (session && session.destroy) { try { session.destroy(); } catch (e) {} }
      button.disabled = false;
    }
  }

  async function initDiagnostics() {
    diagBase = {
      userAgent: navigator.userAgent,
      secureContext: window.isSecureContext,
      origin: location.origin,
      language: navigator.language,
      webgpu: { present: 'gpu' in navigator },
      LanguageModel: typeof LanguageModel !== 'undefined' ? 'present' : 'absent',
      aiLanguageModel: typeof window.ai !== 'undefined' && window.ai && window.ai.languageModel ? 'present' : 'absent'
    };
    if (diagBase.webgpu.present) {
      try { diagBase.webgpu.adapter = !!(await navigator.gpu.requestAdapter()); } catch (e) { diagBase.webgpu.adapter = 'error: ' + (e.message || e); }
    }
    renderDiagnostics('checking…');
    await refreshBuiltinStatus(false);
  }

  // ---------- Tabs ----------
  function setTab(tab) {
    activeTab = tab === 'experimental' ? 'experimental' : 'simple';
    const simple = activeTab === 'simple';
    $('tab-simple').classList.toggle('active', simple);
    $('tab-experimental').classList.toggle('active', !simple);
    $('tab-simple').setAttribute('aria-selected', simple ? 'true' : 'false');
    $('tab-experimental').setAttribute('aria-selected', simple ? 'false' : 'true');
    $('panel-simple').hidden = !simple;
    $('panel-experimental').hidden = simple;
    try {
      history.replaceState(null, '', simple ? location.pathname + location.search : '#experimental');
    } catch (e) {}
    if (simple) {
      const cfg = readConfig();
      if (cfg.valid) initWidget(cfg);
    } else if (API) {
      const cfg = readConfig();
      const opts = { selector: '#expTranscript', fillMode: 'field', engine: cfg.valid ? cfg.engine : 'browser', showLanguagePicker: true, observe: false };
      if (cfg.valid) {
        if (cfg.language) opts.language = cfg.language;
        if (cfg.languages) opts.languages = cfg.languages;
      }
      try { API.init(opts); } catch (err) { console.error(err); }
    }
    updateExpDevScript();
  }

  function initPlayground() {
    bindSimpleTab();
    bindExperimentalTab();
    $('tab-simple').addEventListener('click', () => setTab('simple'));
    $('tab-experimental').addEventListener('click', () => setTab('experimental'));
    updateEngineState();
    const cfg = readConfig();
    if (cfg.valid) {
      updateDeveloperCode(cfg);
      updateExtensionSummary(cfg);
    }
    setTab(location.hash === '#experimental' ? 'experimental' : 'simple');
    initDiagnostics();
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', initPlayground);
  else initPlayground();
})();
