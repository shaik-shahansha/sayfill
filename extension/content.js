(function () {
  'use strict';
  var DEFAULTS = { enabled: true, engine: 'browser', fillMode: 'field', showLanguagePicker: true, languages: null, language: '' };

  function apply(settings) {
    if (!window.Sayfill) return;
    var s = Object.assign({}, DEFAULTS, settings || {});
    if (!s.enabled) {
      window.Sayfill.destroy();
      return;
    }
    var options = {
      engine: s.engine,
      fillMode: s.fillMode,
      showLanguagePicker: s.showLanguagePicker,
      tinyasrBase: s.engine === 'tinyasr' && chrome.runtime && chrome.runtime.getURL ? chrome.runtime.getURL('tinyasr/') : null
    };
    if (Array.isArray(s.languages) && s.languages.length) options.languages = s.languages;
    if (s.language) options.language = s.language;
    window.Sayfill.init(options);
  }

  if (typeof chrome !== 'undefined' && chrome.storage && chrome.storage.sync) {
    chrome.storage.sync.get(DEFAULTS, apply);
    chrome.storage.onChanged.addListener(function (changes, area) {
      if (area === 'sync') chrome.storage.sync.get(DEFAULTS, apply);
    });
  } else {
    apply(DEFAULTS);
  }
})();
