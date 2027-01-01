const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const source = fs.readFileSync(path.join(__dirname, '..', 'freeflow.js'), 'utf8');
const window = {};
vm.runInNewContext(source, { window });
const ff = window.SayfillFreeflow;

const transcript = 'My name is Ramesh Kumar, I live in Bangalore, my phone number is 9876543210, and I want to apply for a new connection.';
const select = {
  options: [
    { value: '', textContent: 'Choose…' },
    { value: 'new', textContent: 'New connection' },
    { value: 'transfer', textContent: 'Transfer' },
    { value: 'complaint', textContent: 'Complaint' }
  ]
};

test('free-flow rule extraction pulls common fields from one sentence', () => {
  assert.equal(ff.extractSlot('name', transcript).value, 'Ramesh Kumar');
  assert.equal(ff.extractSlot('city', transcript).value, 'Bangalore');
  assert.equal(ff.extractSlot('phone', transcript).value, '9876543210');
  assert.equal(ff.extractSlot('email', 'My email is ramesh at example dot com').value, 'ramesh@example.com');
});

test('select matching handles option values, labels, and echoed option lists', () => {
  assert.equal(ff.matchOption(select, 'new', transcript).value, 'new');
  assert.equal(ff.matchOption(select, 'New connection', transcript).value, 'new');
  assert.equal(ff.matchOption(select, 'new|transfer|complaint', transcript).value, 'new');
  assert.equal(ff.matchOption(select, 'transfer', transcript).value, 'transfer');
  assert.equal(ff.matchOption(select, '', transcript).value, 'new');
  assert.equal(ff.matchOption(select, 'nonsense', 'nothing relevant here'), null);
});
