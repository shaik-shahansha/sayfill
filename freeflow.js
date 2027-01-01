/* Sayfill free-flow playground helper: deterministic rule-based extraction (no AI). */
(function (global) {
  'use strict';

  const SLOT_PATTERNS = {
    name: [/(?:my\s+)?(?:full\s+)?name\s*(?:is|:)?\s+([\p{L}][\p{L}\p{M}'.\- ]*?)(?=\s*(?:,|\.|;|\band\b|$))/iu],
    city: [/(?:i\s+live\s+in|i(?:'m| am)\s+from|my\s+(?:city|town|village)\s+is|city)\s*:?\s+([\p{L}][\p{L}\p{M}'.\- ]*?)(?=\s*(?:,|\.|;|\band\b|$))/iu],
    phone: [/(?:my\s+)?(?:phone|mobile|telephone)(?:\s+number)?\s*(?:is|:)?\s*(\+?\d[\d\s().\-]{6,}\d)/iu],
    email: [/(?:my\s+)?e-?mail(?:\s+address)?\s*(?:is|:)?\s+([A-Za-z0-9._%+\-]+\s*(?:@|at)\s*[A-Za-z0-9.\-]+\s*(?:\.|dot)\s*[A-Za-z]{2,})/i],
    address: [/(?:my\s+)?address\s*(?:is|:)?\s+(.+?)(?=\s*(?:,?\s*(?:my\s+|and\s+i\b))|[.;]$|$)/iu],
    subject: [/(?:my\s+)?subject\s*(?:is|:)?\s+(.+?)(?=\s*(?:,|\.|;|$))/iu],
    message: [/(?:my\s+)?(?:message|comment|reason)\s*(?:is|:)?\s+(.+?)(?=\s*(?:,|\.|;|$))/iu]
  };

  const norm = value => String(value || '').toLowerCase().replace(/[^\p{L}\p{N}]+/gu, ' ').trim();
  const labelText = el => (el.labels && el.labels[0] ? el.labels[0].textContent : '').replace(/[*:]/g, '').trim();

  function slotFor(el) {
    const hint = [el.name, el.id, el.getAttribute('autocomplete'), el.getAttribute('aria-label'), labelText(el), el.placeholder].join(' ').toLowerCase();
    if (el.type === 'email' || /e-?mail/.test(hint)) return 'email';
    if (el.type === 'tel' || /phone|mobile|\btel\b/.test(hint)) return 'phone';
    if (/city|town|village/.test(hint)) return 'city';
    if (/address/.test(hint) && !/e-?mail/.test(hint)) return 'address';
    if (/message|comment|reason|\bnotes?\b/.test(hint)) return 'message';
    if (/subject|topic|enquiry|inquiry/.test(hint)) return 'subject';
    if (/\bname\b/.test(hint) && !/user|company/.test(hint)) return 'name';
    return null;
  }

  function extractSlot(slot, text) {
    for (const re of SLOT_PATTERNS[slot] || []) {
      const match = text.match(re);
      if (!match) continue;
      let value = (match[1] || '').trim().replace(/^(?:is|:)\s+/i, '');
      if (slot === 'email') value = value.replace(/\s+at\s+/i, '@').replace(/\s+dot\s+/gi, '.').replace(/\s+/g, '');
      if (slot === 'phone') value = value.replace(/[^\d+]/g, '').replace(/(?!^)\+/g, '');
      if (slot === 'name' || slot === 'city' || slot === 'subject') value = value.replace(/\s+/g, ' ');
      if (value) return { value, confidence: 0.95, rule: slot };
    }
    return null;
  }

  function setValue(el, value) {
    const proto = el.tagName === 'SELECT' ? HTMLSelectElement.prototype : el.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
    const setter = Object.getOwnPropertyDescriptor(proto, 'value')?.set;
    if (setter) setter.call(el, value); else el.value = value;
    el.dispatchEvent(new Event('input', { bubbles: true }));
    el.dispatchEvent(new Event('change', { bubbles: true }));
  }

  function matchOption(el, value, transcript) {
    const options = [...el.options].filter(o => o.value && o.textContent.trim());
    const rawValue = String(value || '').trim();
    const text = norm(transcript);
    if (rawValue && !/[|/]/.test(rawValue)) {
      const n = norm(rawValue);
      const scored = [];
      for (const option of options) {
        const ov = norm(option.value);
        const ol = norm(option.textContent);
        let score = 0;
        if (n === ov || n === ol) score = 100;
        else if (ol && n.includes(ol)) score = ol.length;
        else if (ov.length >= 3 && n.includes(ov)) score = ov.length - 1;
        else if (ol && ol.includes(n)) score = n.length;
        if (score) scored.push({ option, score });
      }
      scored.sort((a, b) => b.score - a.score);
      if (scored.length === 1) return scored[0].option;
      if (scored.length > 1 && scored[0].score === 100 && scored[1].score < 100) return scored[0].option;
    }
    if (text) {
      const hits = options.filter(o => norm(o.textContent).length >= 3 && text.includes(norm(o.textContent)));
      hits.sort((a, b) => norm(b.textContent).length - norm(a.textContent).length);
      if (hits[0]) return hits[0];
      const valueHits = options.filter(o => norm(o.value).length >= 3 && text.includes(norm(o.value)));
      return valueHits[0] || null;
    }
    return null;
  }

  function extract(form, transcript) {
    const filled = [], skipped = [];
    const text = String(transcript || '').trim();
    const fields = [...form.querySelectorAll('input:not([type="hidden"]):not([type="submit"]):not([type="button"]):not([type="password"]), textarea, select')];
    for (const el of fields) {
      if (el.disabled || el.readOnly || el.hasAttribute('data-sayfill-ignore')) { skipped.push(el.id || el.name); continue; }
      if (el.tagName === 'SELECT') {
        const option = matchOption(el, '', text);
        if (option) {
          setValue(el, option.value);
          filled.push({ id: el.id || el.name, value: option.value, label: option.textContent.trim(), confidence: 0.9, rule: 'select-option' });
        } else skipped.push(el.id || el.name);
        continue;
      }
      const slot = slotFor(el);
      const hit = slot ? extractSlot(slot, text) : null;
      if (hit) {
        setValue(el, hit.value);
        filled.push({ id: el.id || el.name, value: hit.value, confidence: hit.confidence, rule: hit.rule });
      } else skipped.push(el.id || el.name);
    }
    return { filled, skipped };
  }

  global.SayfillFreeflow = { extract, extractSlot, slotFor, matchOption, setValue, norm };
})(window);
