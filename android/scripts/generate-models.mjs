#!/usr/bin/env node
// Generates android/app/src/main/assets/models.json from the pinned TinyASR manifest
// and Sayfill's existing LOCALES table. Run from the repository root:
//   node android/scripts/generate-models.mjs
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const repoRoot = path.resolve(here, '..', '..');
const androidRoot = path.resolve(here, '..');
const upstreamPath = path.join(androidRoot, 'third_party', 'tinyasr', 'models.json');
const sizesPath = path.join(androidRoot, 'third_party', 'tinyasr', 'model-sizes.json');
const sayfillPath = path.join(repoRoot, 'dist', 'sayfill.js');
const outputPath = path.join(androidRoot, 'app', 'src', 'main', 'assets', 'models.json');
const TINYASR_COMMIT = 'caecfc07cc1ebc5cc13337642ae7641c56455a6d';
const TINYASR_VERSION = 10;

const upstream = JSON.parse(fs.readFileSync(upstreamPath, 'utf8'));
const sizes = JSON.parse(fs.readFileSync(sizesPath, 'utf8'));
const helperNames = new Set(['tinylid', 'tinypar', 'silero-vad']);
const helperKey = { tinylid: 'lid', tinypar: 'para', 'silero-vad': 'vad' };
const helpers = {};
const packs = [];
for (const entry of upstream) {
  const file = entry.model.split('/').pop();
  const fileName = file.replace(/\.gz$/, '');
  const sizeBytes = sizes[file] || sizes[`${fileName}`] || 0;
  const mirrorUrl = `https://raw.githubusercontent.com/dkaraush/tinyasr/${TINYASR_COMMIT}/models/${file}`;
  if (entry.languages.length === 1 && helperNames.has(entry.languages[0])) {
    helpers[helperKey[entry.languages[0]]] = { file: fileName, url: entry.model, mirrorUrl, version: entry.version, sizeBytes };
    continue;
  }
  const id = fileName.replace(/\.tzf$/, '');
  packs.push({ id, file: fileName, url: entry.model, mirrorUrl, version: entry.version, sizeBytes, languages: entry.languages });
}

const source = fs.readFileSync(sayfillPath, 'utf8');
const match = source.match(/const LOCALES=Object\.fromEntries\(`([^`]+)`/s);
if (!match) throw new Error('Could not read LOCALES from dist/sayfill.js');
const locales = match[1].split('|').map(row => {
  const [id, , name] = row.split(':');
  return { id, name };
});

// One model language per Sayfill locale. Keys are Sayfill locale ids; values are [pack id, TinyASR language code].
const mapping = {
  en: ['en-ru-uk', 'en'], zh: ['zh', 'zh-Hans'], 'zh-TW': ['zh', 'zh-Hant'], yue: ['yue', 'yue'],
  es: ['en-es-it-pt', 'es'], hi: ['hi-mr-ur', 'hi'], ar: ['ar', 'ar'], pt: ['en-es-it-pt', 'pt'],
  bn: ['bn', 'bn'], ru: ['en-ru-uk', 'ru'], ja: ['ja', 'ja'], fr: ['fr-de', 'fr'], de: ['fr-de', 'de'],
  ur: ['hi-mr-ur', 'ur'], id: ['id-ms', 'id'], ms: ['id-ms', 'ms'], pa: ['gu-bn-pa-si-or-as', 'pa'],
  mr: ['hi-mr-ur', 'mr'], te: ['ta-te-kn-ml', 'te'], ta: ['ta-te-kn-ml', 'ta'], kn: ['ta-te-kn-ml', 'kn'],
  ml: ['ta-te-kn-ml', 'ml'], gu: ['gu-bn-pa-si-or-as', 'gu'], or: ['gu-bn-pa-si-or-as', 'or'],
  as: ['gu-bn-pa-si-or-as', 'as'], si: ['gu-bn-pa-si-or-as', 'si'], tr: ['tr-az', 'tr'], az: ['tr-az', 'az'],
  ko: ['ko', 'ko'], vi: ['vi', 'vi'], it: ['en-es-it-pt', 'it'], fa: ['fa', 'fa'], th: ['th-lo', 'th'],
  lo: ['th-lo', 'lo'], my: ['my', 'my'], km: ['en-km', 'km'], am: ['am', 'am'], pl: ['pl-cs-sk', 'pl'],
  uk: ['en-ru-uk', 'uk'], cs: ['pl-cs-sk', 'cs'], sk: ['pl-cs-sk', 'sk'], ro: ['ro-sq', 'ro'], sq: ['ro-sq', 'sq'],
  nl: ['nl-sv-no-da-is-af', 'nl'], af: ['nl-sv-no-da-is-af', 'af'], sv: ['nl-sv-no-da-is-af', 'sv'],
  da: ['nl-sv-no-da-is-af', 'da'], nb: ['nl-sv-no-da-is-af', 'no-Bokmål'], nn: ['nl-sv-no-da-is-af', 'no-Nynorsk'],
  is: ['nl-sv-no-da-is-af', 'is'], fi: ['hu-fi-et', 'fi'], et: ['hu-fi-et', 'et'], lv: ['lt-lv', 'lv'],
  lt: ['lt-lv', 'lt'], hu: ['hu-fi-et', 'hu'], el: ['el', 'el'], bg: ['bg-sr-hr-bs-sl-mk', 'bg'],
  sr: ['bg-sr-hr-bs-sl-mk', 'sr'], hr: ['bg-sr-hr-bs-sl-mk', 'hr'], bs: ['bg-sr-hr-bs-sl-mk', 'bs'],
  sl: ['bg-sr-hr-bs-sl-mk', 'sl'], mk: ['bg-sr-hr-bs-sl-mk', 'mk'], be: ['be', 'be'], he: ['he', 'he'],
  hy: ['ka-hy', 'hy'], ka: ['ka-hy', 'ka'], kk: ['kk-ky', 'kk'], ky: ['kk-ky', 'ky'], uz: ['uz', 'uz-Latn'],
  tg: ['tg', 'tg'], tk: ['tk', 'tk'], tt: ['tt-ba', 'tt'], ba: ['tt-ba', 'ba'], mn: ['mn', 'mn'],
  ku: ['ku', 'ku-Kurmanji'], ckb: ['ku', 'ku-Sorani'],
};

const packById = new Map(packs.map(p => [p.id, p]));
const englishNames = (() => {
  try { return new Intl.DisplayNames(['en'], { type: 'language' }); } catch { return null; }
})();

const outputLocales = locales.map(locale => {
  const pair = mapping[locale.id];
  if (!pair) throw new Error(`Missing language mapping for ${locale.id}`);
  const [packId, modelLang] = pair;
  const pack = packById.get(packId);
  if (!pack) throw new Error(`Unknown pack ${packId} for ${locale.id}`);
  if (!pack.languages.some(l => l.toLowerCase() === modelLang.toLowerCase())) {
    throw new Error(`Pack ${packId} does not list ${modelLang}`);
  }
  const englishName = englishNames?.of(locale.id) || locale.id;
  return { id: locale.id, name: locale.name, englishName, pack: packId, modelLang };
});

const catalog = {
  schema: 1,
  tinyasrVersion: TINYASR_VERSION,
  upstreamCommit: TINYASR_COMMIT,
  helpers,
  packs,
  locales: outputLocales,
};

fs.mkdirSync(path.dirname(outputPath), { recursive: true });
fs.writeFileSync(outputPath, JSON.stringify(catalog, null, 2) + '\n');
console.log(`Wrote ${outputPath}`);
console.log(`${outputLocales.length} locales, ${packs.length} model packs, helpers: ${Object.keys(helpers).join(', ')}`);
