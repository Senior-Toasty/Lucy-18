import test from 'node:test';
import assert from 'node:assert/strict';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import {
  escapeHtml,
  findDocEntry,
  handleDocRequest,
  renderMarkdown,
  resolveSafePath,
} from './docsServer.mjs';

const rootDir = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');

test('escapeHtml neutralizes HTML injection characters', () => {
  assert.equal(escapeHtml('<script>"alert"</script>'), '&lt;script&gt;&quot;alert&quot;&lt;/script&gt;');
});

test('resolveSafePath blocks path traversal outside workspace root', () => {
  assert.throws(() => resolveSafePath(rootDir, '../etc/passwd'), /escapes workspace root/);
  assert.equal(resolveSafePath(rootDir, 'HANDOFF.md'), path.join(rootDir, 'HANDOFF.md'));
});

test('findDocEntry defaults to handoff and returns null for unknown ids', () => {
  assert.equal(findDocEntry('')?.id, 'handoff');
  assert.equal(findDocEntry('architecture')?.file, 'docs/ARCHITECTURE.md');
  assert.equal(findDocEntry('nonexistent-doc'), null);
});

test('renderMarkdown converts headings, tables, lists, and code blocks safely', () => {
  const md = [
    '# Heading 1',
    '',
    '- [x] Done item',
    '- [ ] Open item',
    '',
    '| A | B |',
    '|---|---|',
    '| 1 | <safe> |',
  ].join('\n');

  const html = renderMarkdown(md);
  assert.match(html, /<h1>Heading 1<\/h1>/);
  assert.match(html, /&#9745;<\/span> Done item/);
  assert.match(html, /&#9744;<\/span> Open item/);
  assert.match(html, /<table><thead><tr>\n<th>A<\/th>\n<th>B<\/th>\n<\/tr><\/thead>/);
  assert.match(html, /<td>&lt;safe&gt;<\/td>/);
});

test('handleDocRequest serves valid Stage 0 docs and 404s unknown slugs', async () => {
  const ok = await handleDocRequest(rootDir, 'architecture');
  assert.equal(ok.statusCode, 200);
  assert.match(ok.html, /Lucy — Target Android Architecture/);

  const missing = await handleDocRequest(rootDir, 'does-not-exist');
  assert.equal(missing.statusCode, 404);
  assert.match(missing.html, /Document not found/);
});
