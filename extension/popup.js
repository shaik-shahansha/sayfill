const DEFAULTS = { enabled: true, engine: 'browser', fillMode: 'field', showLanguagePicker: true, languages: null, language: '', pausedSites: [], fieldTypes: null, siteSelectors: {} };
const TYPES = ((window.Sayfill && window.Sayfill.fieldTypes) || [['text', 'Text'], ['search', 'Search'], ['email', 'Email'], ['tel', 'Phone'], ['url', 'URL'], ['textarea', 'Textarea'], ['contenteditable', 'Editable text']]);
const ALL = ((window.Sayfill && window.Sayfill.allLanguages) || []).map(([value, label]) => {
  let english = '';
  try { english = new Intl.DisplayNames(['en'], { type: 'language' }).of(value.split('-')[0]) || ''; } catch (e) {}
  return { value, label, search: (label + ' ' + english + ' ' + value).toLowerCase() };
});
const $ = id => document.getElementById(id);
const ids = ['enabled', 'engine', 'fillMode', 'showLanguagePicker'];
const selected = new Set();
const selectedTypes = new Set();
let currentSite = '';
let pausedSites = [];
let siteSelectors = {};

function siteOf(url) {
  try {
    const u = new URL(url);
    if (u.protocol !== 'http:' && u.protocol !== 'https:') return '';
    return u.hostname.replace(/^www\./i, '').toLowerCase();
  } catch (e) {
    return '';
  }
}

function status(text) {
  $('status').textContent = text;
}

function updateStatus() {
  if (!$('enabled').checked) {
    status('Paused on all websites.');
  } else if (currentSite && pausedSites.indexOf(currentSite) !== -1) {
    status('Paused on ' + currentSite + '.');
  } else {
    status('Active on every page.');
  }
}

function loadSite() {
  if (!chrome.tabs || !chrome.tabs.query) {
    $('siteBox').hidden = true;
    updateStatus();
    return;
  }
  chrome.tabs.query({ active: true, currentWindow: true }, tabs => {
    const tab = tabs && tabs[0];
    currentSite = tab && tab.url ? siteOf(tab.url) : '';
    if (!currentSite) {
      $('siteBox').hidden = true;
      updateStatus();
      return;
    }
    $('siteBox').hidden = false;
    $('siteName').textContent = currentSite;
    $('pauseSite').checked = pausedSites.indexOf(currentSite) !== -1;
    $('siteSelector').value = siteSelectors[currentSite] || '';
    updateStatus();
  });
}

function count() {
  $('langCount').textContent = selected.size + ' of ' + ALL.length + ' selected';
}

function updateTypeCount() {
  $('typeCount').textContent = selectedTypes.size === TYPES.length ? 'All' : selectedTypes.size + ' of ' + TYPES.length;
}

function renderFieldTypes() {
  $('fieldTypes').innerHTML = TYPES.map(([id, label]) =>
    '<label><input type="checkbox" value="' + id.replace(/"/g, '&quot;') + '"' + (selectedTypes.has(id) ? ' checked' : '') + '><span>' + label.replace(/</g, '&lt;') + '</span></label>'
  ).join('');
  $('fieldTypes').querySelectorAll('input').forEach(cb => {
    cb.addEventListener('change', () => {
      if (cb.checked) {
        selectedTypes.add(cb.value);
      } else {
        selectedTypes.delete(cb.value);
        if (!selectedTypes.size) {
          selectedTypes.add(cb.value);
          cb.checked = true;
          status('Pick at least one field type.');
          return;
        }
      }
      updateTypeCount();
      save();
    });
  });
  updateTypeCount();
}

function validSelector(value) {
  try {
    document.createDocumentFragment().querySelector(value);
    return true;
  } catch (e) {
    return false;
  }
}

function refreshLanguageSelect() {
  const current = $('language').value;
  const options = ['<option value="">Auto (browser language)</option>'].concat(
    ALL.filter(l => selected.has(l.value)).map(l => '<option value="' + l.value.replace(/"/g, '&quot;') + '">' + l.label.replace(/</g, '&lt;') + '</option>')
  );
  $('language').innerHTML = options.join('');
  $('language').value = selected.has(current) ? current : '';
}

function renderLanguages() {
  $('langList').innerHTML = ALL.map(l =>
    '<label data-label="' + l.search.replace(/"/g, '&quot;') + '"><input type="checkbox" value="' + l.value.replace(/"/g, '&quot;') + '"' + (selected.has(l.value) ? ' checked' : '') + '><span>' + l.label.replace(/</g, '&lt;') + '</span></label>'
  ).join('');
  $('langList').querySelectorAll('input').forEach(cb => {
    cb.addEventListener('change', () => {
      if (cb.checked) selected.add(cb.value); else selected.delete(cb.value);
      count();
      refreshLanguageSelect();
      save();
    });
  });
  count();
  refreshLanguageSelect();
}

function filterLanguages() {
  const q = $('langSearch').value.trim().toLowerCase();
  $('langList').querySelectorAll('label').forEach(label => {
    label.classList.toggle('hidden', !!q && !label.dataset.label.includes(q));
  });
}

function load() {
  chrome.storage.sync.get(DEFAULTS, s => {
    $('enabled').checked = s.enabled;
    $('engine').value = s.engine;
    $('fillMode').value = s.fillMode;
    $('showLanguagePicker').checked = s.showLanguagePicker;
    const saved = Array.isArray(s.languages) && s.languages.length ? s.languages : ALL.map(l => l.value);
    selected.clear();
    saved.forEach(code => { if (ALL.some(l => l.value === code)) selected.add(code); });
    pausedSites = Array.isArray(s.pausedSites) ? s.pausedSites.slice() : [];
    const savedTypes = Array.isArray(s.fieldTypes) && s.fieldTypes.length ? s.fieldTypes : TYPES.map(t => t[0]);
    selectedTypes.clear();
    savedTypes.forEach(id => { if (TYPES.some(t => t[0] === id)) selectedTypes.add(id); });
    if (!selectedTypes.size) TYPES.forEach(t => selectedTypes.add(t[0]));
    siteSelectors = s.siteSelectors && typeof s.siteSelectors === 'object' && !Array.isArray(s.siteSelectors) ? Object.assign({}, s.siteSelectors) : {};
    renderFieldTypes();
    renderLanguages();
    if (s.language && selected.has(s.language)) $('language').value = s.language;
    loadSite();
  });
}

function save() {
  if (!selected.size) {
    status('Pick at least one language.');
    return;
  }
  const s = {
    enabled: $('enabled').checked,
    engine: $('engine').value,
    fillMode: $('fillMode').value,
    showLanguagePicker: $('showLanguagePicker').checked,
    languages: [...selected],
    language: $('language').value,
    pausedSites: pausedSites.slice(),
    fieldTypes: [...selectedTypes],
    siteSelectors: Object.assign({}, siteSelectors)
  };
  chrome.storage.sync.set(s, updateStatus);
}

ids.forEach(id => $(id).addEventListener('change', save));
$('language').addEventListener('change', save);
$('pauseSite').addEventListener('change', () => {
  if (!currentSite) return;
  if ($('pauseSite').checked) {
    if (pausedSites.indexOf(currentSite) === -1) pausedSites.push(currentSite);
  } else {
    pausedSites = pausedSites.filter(site => site !== currentSite);
  }
  chrome.storage.sync.set({ pausedSites: pausedSites.slice() }, updateStatus);
});
$('siteSelector').addEventListener('change', () => {
  if (!currentSite) return;
  const value = $('siteSelector').value.trim();
  const old = siteSelectors[currentSite] || '';
  if (value && !validSelector(value)) {
    status('Invalid CSS selector.');
    $('siteSelector').value = old;
    return;
  }
  if (value) siteSelectors[currentSite] = value; else delete siteSelectors[currentSite];
  if (value !== old) chrome.storage.sync.set({ siteSelectors: Object.assign({}, siteSelectors) }, updateStatus);
});
$('langSearch').addEventListener('input', filterLanguages);
$('langAll').addEventListener('click', () => {
  ALL.forEach(l => selected.add(l.value));
  renderLanguages();
  save();
});
$('langNone').addEventListener('click', () => {
  selected.clear();
  renderLanguages();
  status('Pick at least one language.');
});
load();
