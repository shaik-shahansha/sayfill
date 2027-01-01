(function () {
  'use strict';
  var DEFAULTS = { enabled: true, engine: 'browser', fillMode: 'field', showLanguagePicker: true, languages: null, language: '', pausedSites: [], fieldTypes: null, siteSelectors: {} };

  function siteOf(url) {
    try {
      var u = new URL(url);
      if (u.protocol !== 'http:' && u.protocol !== 'https:') return '';
      return u.hostname.replace(/^www\./i, '').toLowerCase();
    } catch (e) {
      return '';
    }
  }

  function apply(settings) {
    if (!window.Sayfill) return;
    var s = Object.assign({}, DEFAULTS, settings || {});
    var site = siteOf(location.href);
    var paused = site && Array.isArray(s.pausedSites) && s.pausedSites.indexOf(site) !== -1;
    if (!s.enabled || paused) {
      window.Sayfill.destroy();
      return;
    }
    var options = {
      engine: s.engine,
      fillMode: s.fillMode,
      showLanguagePicker: s.showLanguagePicker,
      tinyasrBase: (s.engine === 'tinyasr' || s.engine === 'auto') && chrome.runtime && chrome.runtime.getURL ? chrome.runtime.getURL('tinyasr/') : null
    };
    if (Array.isArray(s.languages) && s.languages.length) options.languages = s.languages;
    if (s.language) options.language = s.language;
    var siteSelectors = s.siteSelectors && typeof s.siteSelectors === 'object' && !Array.isArray(s.siteSelectors) ? s.siteSelectors : {};
    var selector = site && typeof siteSelectors[site] === 'string' ? siteSelectors[site].trim() : '';
    if (selector) {
      try {
        document.createDocumentFragment().querySelector(selector);
        options.selector = selector;
      } catch (e) {}
    }
    if (Array.isArray(s.fieldTypes) && s.fieldTypes.length) options.types = s.fieldTypes;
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
