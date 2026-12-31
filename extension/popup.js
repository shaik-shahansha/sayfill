const DEFAULTS = { enabled: true, engine: 'browser', fillMode: 'field', showLanguagePicker: true, languages: null, language: '' };
const ALL = ((window.Sayfill && window.Sayfill.allLanguages) || []).map(([value, label]) => {
  let english = '';
  try { english = new Intl.DisplayNames(['en'], { type: 'language' }).of(value.split('-')[0]) || ''; } catch (e) {}
  return { value, label, search: (label + ' ' + english + ' ' + value).toLowerCase() };
});
const $ = id => document.getElementById(id);
const ids = ['enabled', 'engine', 'fillMode', 'showLanguagePicker'];
const selected = new Set();

function status(text) {
  $('status').textContent = text;
}

function count() {
  $('langCount').textContent = selected.size + ' of ' + ALL.length + ' selected';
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
    renderLanguages();
    if (s.language && selected.has(s.language)) $('language').value = s.language;
    status(s.enabled ? 'Active on every page.' : 'Paused on all websites.');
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
    language: $('language').value
  };
  chrome.storage.sync.set(s, () => status(s.enabled ? 'Active on every page.' : 'Paused on all websites.'));
}

ids.forEach(id => $(id).addEventListener('change', save));
$('language').addEventListener('change', save);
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
