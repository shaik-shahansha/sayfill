const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const src = path.join(root, 'dist', 'sayfill.js');
const dest = path.join(root, 'extension', 'sayfill.js');

fs.mkdirSync(path.dirname(dest), { recursive: true });
fs.copyFileSync(src, dest);
console.log('Synced dist/sayfill.js -> extension/sayfill.js');
