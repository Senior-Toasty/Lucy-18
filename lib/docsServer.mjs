import fs from 'node:fs/promises';
import path from 'node:path';

export const DOC_CATALOG = [
  { id: 'handoff', title: 'Handoff', file: 'HANDOFF.md', group: 'Stage 0' },
  { id: 'architecture', title: 'Target Architecture', file: 'docs/ARCHITECTURE.md', group: 'Stage 0' },
  { id: 'roadmap', title: 'Development Roadmap', file: 'docs/DEVELOPMENT_ROADMAP.md', group: 'Stage 0' },
  { id: 'decisions', title: 'Architecture Decisions & Conflicts', file: 'docs/ARCHITECTURE_DECISIONS.md', group: 'Stage 0' },
  { id: 'progress', title: 'Progress Log', file: 'docs/PROGRESS.md', group: 'Stage 0' },
  { id: 'gemini', title: 'Mandatory Rules (GEMINI.md)', file: 'GEMINI.md', group: 'Reference' },
  { id: 'readme', title: 'Repository README', file: 'README.md', group: 'Reference' },
  { id: 'rebuild-spec', title: 'Original Rebuild Spec', file: 'docs/architecture/LUCY_REBUILD_ARCHITECTURE.md', group: 'Reference' },
  { id: 'audit', title: 'Audit Report', file: 'docs/audits/LUCY_AUDIT_REPORT.md', group: 'Reference' },
  { id: 'inventory', title: 'Feature Inventory', file: 'docs/planning/LUCY_FEATURE_INVENTORY.md', group: 'Reference' },
  { id: 'checklist', title: 'Migration Checklist', file: 'docs/planning/LUCY_MIGRATION_CHECKLIST.md', group: 'Reference' },
  { id: 'lucy-2-roadmap', title: 'Lucy 2.0 Roadmap', file: 'docs/LUCY_2_0_ROADMAP.md', group: 'Reference' },
  { id: 'release-prep', title: 'Release Preparation (Stage 9)', file: 'docs/RELEASE_PREPARATION.md', group: 'Reference' },
];

export function escapeHtml(text) {
  return String(text)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

export function findDocEntry(docId) {
  const id = docId || 'handoff';
  return DOC_CATALOG.find((entry) => entry.id === id) ?? null;
}

export function resolveSafePath(rootDir, relativeFile) {
  const resolvedRoot = path.resolve(rootDir);
  const resolvedTarget = path.resolve(resolvedRoot, relativeFile);
  if (resolvedTarget !== resolvedRoot && !resolvedTarget.startsWith(resolvedRoot + path.sep)) {
    throw new Error('Path escapes workspace root');
  }
  return resolvedTarget;
}

function renderInline(raw) {
  let out = escapeHtml(raw);
  out = out.replace(/`([^`]+)`/g, '<code>$1</code>');
  out = out.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
  out = out.replace(/\*([^*]+)\*/g, '<em>$1</em>');
  return out;
}

export function renderMarkdown(markdown) {
  const lines = String(markdown).replace(/\r\n/g, '\n').split('\n');
  const html = [];
  let inCode = false;
  let listType = null;
  let inTable = false;

  const closeList = () => {
    if (listType) {
      html.push(listType === 'ol' ? '</ol>' : '</ul>');
      listType = null;
    }
  };

  const closeTable = () => {
    if (inTable) {
      html.push('</tbody></table></div>');
      inTable = false;
    }
  };

  for (let i = 0; i < lines.length; i++) {
    const line = lines[i];

    if (line.trim().startsWith('```')) {
      closeList();
      closeTable();
      if (!inCode) {
        inCode = true;
        html.push('<pre><code>');
      } else {
        inCode = false;
        html.push('</code></pre>');
      }
      continue;
    }

    if (inCode) {
      html.push(escapeHtml(line) + '\n');
      continue;
    }

    const trimmed = line.trim();
    if (!trimmed) {
      closeList();
      closeTable();
      continue;
    }

    if (trimmed === '---' || trimmed === '***') {
      closeList();
      closeTable();
      html.push('<hr />');
      continue;
    }

    if (trimmed.startsWith('|') && trimmed.endsWith('|')) {
      closeList();
      const cells = trimmed
        .slice(1, -1)
        .split('|')
        .map((c) => c.trim());
      const nextLine = lines[i + 1]?.trim() ?? '';
      const isSeparator = cells.every((c) => /^:?-{2,}:?$/.test(c));

      if (isSeparator) {
        continue;
      }

      if (!inTable && nextLine.startsWith('|') && nextLine.includes('---')) {
        inTable = true;
        html.push('<div class="table-wrap"><table><thead><tr>');
        for (const cell of cells) {
          html.push(`<th>${renderInline(cell)}</th>`);
        }
        html.push('</tr></thead><tbody>');
        continue;
      }

      if (inTable) {
        html.push('<tr>');
        for (const cell of cells) {
          html.push(`<td>${renderInline(cell)}</td>`);
        }
        html.push('</tr>');
        continue;
      }
    } else {
      closeTable();
    }

    const headingMatch = /^(#{1,4})\s+(.*)$/.exec(trimmed);
    if (headingMatch) {
      closeList();
      const level = headingMatch[1].length;
      html.push(`<h${level}>${renderInline(headingMatch[2])}</h${level}>`);
      continue;
    }

    if (trimmed.startsWith('> ')) {
      closeList();
      html.push(`<blockquote>${renderInline(trimmed.slice(2))}</blockquote>`);
      continue;
    }

    const ulMatch = /^[-*]\s+(.*)$/.exec(trimmed);
    if (ulMatch) {
      if (listType !== 'ul') {
        closeList();
        listType = 'ul';
        html.push('<ul>');
      }
      const taskMatch = /^\[( |x|X)\]\s+(.*)$/.exec(ulMatch[1]);
      if (taskMatch) {
        const checked = taskMatch[1].toLowerCase() === 'x';
        html.push(
          `<li class="task"><span class="box" aria-hidden="true">${checked ? '&#9745;' : '&#9744;'}</span> ${renderInline(taskMatch[2])}</li>`
        );
      } else {
        html.push(`<li>${renderInline(ulMatch[1])}</li>`);
      }
      continue;
    }

    const olMatch = /^\d+\.\s+(.*)$/.exec(trimmed);
    if (olMatch) {
      if (listType !== 'ol') {
        closeList();
        listType = 'ol';
        html.push('<ol>');
      }
      html.push(`<li>${renderInline(olMatch[1])}</li>`);
      continue;
    }

    closeList();
    html.push(`<p>${renderInline(trimmed)}</p>`);
  }

  closeList();
  closeTable();
  if (inCode) {
    html.push('</code></pre>');
  }

  return html.join('\n');
}

export function renderPage({ activeDoc, contentHtml, statusCode = 200, errorMessage = null }) {
  const stage0Links = DOC_CATALOG.filter((d) => d.group === 'Stage 0');
  const refLinks = DOC_CATALOG.filter((d) => d.group === 'Reference');

  const renderLinks = (items) =>
    items
      .map((item) => {
        const isActive = activeDoc?.id === item.id;
        return `<li><a href="/?doc=${encodeURIComponent(item.id)}"${isActive ? ' aria-current="page" class="active"' : ''}>${escapeHtml(item.title)}</a></li>`;
      })
      .join('\n');

  const titleText = activeDoc ? `${activeDoc.title} — Lucy Stage 0` : 'Document Not Found — Lucy Stage 0';

  return `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>${escapeHtml(titleText)}</title>
  <style>
    :root {
      --bg: #f6f7fb;
      --surface: #ffffff;
      --ink: #111827;
      --muted: #4b5563;
      --border: #e5e7eb;
      --accent: #d97706;
      --accent-soft: #fef3c7;
      --code-bg: #f3f4f6;
    }
    * { box-sizing: border-box; }
    body {
      margin: 0;
      font-family: Inter, -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      background: var(--bg);
      color: var(--ink);
      line-height: 1.6;
    }
    .layout {
      display: grid;
      grid-template-columns: 280px 1fr;
      min-height: 100vh;
    }
    aside {
      background: var(--surface);
      border-right: 1px solid var(--border);
      padding: 20px 16px;
      position: sticky;
      top: 0;
      height: 100vh;
      overflow-y: auto;
    }
    .brand {
      display: flex;
      align-items: center;
      gap: 10px;
      padding-bottom: 14px;
      margin-bottom: 14px;
      border-bottom: 1px solid var(--border);
    }
    .brand-mark {
      width: 34px;
      height: 34px;
      border-radius: 10px;
      background: var(--accent-soft);
      color: #92400e;
      display: grid;
      place-items: center;
      font-weight: 700;
    }
    .brand h1 { font-size: 16px; margin: 0; }
    .brand p { font-size: 12px; color: var(--muted); margin: 0; }
    .nav-group { font-size: 11px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.06em; color: var(--muted); margin: 16px 8px 6px; }
    nav ul { list-style: none; padding: 0; margin: 0; }
    nav a {
      display: block;
      padding: 8px 10px;
      border-radius: 8px;
      color: var(--ink);
      text-decoration: none;
      font-size: 14px;
    }
    nav a:hover { background: var(--bg); }
    nav a.active { background: var(--accent-soft); color: #92400e; font-weight: 600; }
    main {
      padding: 28px 36px 56px;
      max-width: 980px;
      width: 100%;
    }
    .banner {
      background: var(--surface);
      border: 1px solid var(--border);
      border-left: 4px solid var(--accent);
      border-radius: 10px;
      padding: 12px 16px;
      margin-bottom: 22px;
      font-size: 14px;
    }
    .doc-card {
      background: var(--surface);
      border: 1px solid var(--border);
      border-radius: 12px;
      padding: 28px 32px;
    }
    .doc-meta {
      font-size: 12px;
      color: var(--muted);
      margin-bottom: 14px;
      padding-bottom: 10px;
      border-bottom: 1px solid var(--border);
    }
    h1, h2, h3, h4 { line-height: 1.3; margin-top: 1.4em; margin-bottom: 0.5em; }
    .doc-card > h1:first-of-type { margin-top: 0; }
    code { background: var(--code-bg); padding: 2px 5px; border-radius: 4px; font-size: 0.9em; }
    pre { background: #111827; color: #f9fafb; padding: 14px 16px; border-radius: 8px; overflow-x: auto; }
    pre code { background: transparent; padding: 0; color: inherit; }
    blockquote { margin: 12px 0; padding: 8px 14px; border-left: 3px solid var(--border); color: var(--muted); background: var(--bg); }
    .table-wrap { overflow-x: auto; margin: 14px 0; }
    table { width: 100%; border-collapse: collapse; font-size: 14px; }
    th, td { border: 1px solid var(--border); padding: 8px 10px; text-align: left; vertical-align: top; }
    th { background: var(--bg); font-weight: 600; }
    li.task { list-style: none; margin-left: -18px; }
    hr { border: 0; border-top: 1px solid var(--border); margin: 20px 0; }
    .error-box { background: #fef2f2; border: 1px solid #fecaca; color: #991b1b; padding: 16px; border-radius: 10px; }
    @media (max-width: 820px) {
      .layout { grid-template-columns: 1fr; }
      aside { position: static; height: auto; border-right: 0; border-bottom: 1px solid var(--border); }
      main { padding: 18px 14px 36px; }
      .doc-card { padding: 18px 16px; }
    }
  </style>
</head>
<body data-status="${statusCode}">
  <div class="layout">
    <aside>
      <div class="brand">
        <div class="brand-mark" aria-hidden="true">L</div>
        <div>
          <h1>Lucy</h1>
          <p>Android Rebuild • Stage 0</p>
        </div>
      </div>
      <nav aria-label="Lucy Documentation">
        <div class="nav-group">Stage 0 Deliverables</div>
        <ul>${renderLinks(stage0Links)}</ul>
        <div class="nav-group">Reference Docs</div>
        <ul>${renderLinks(refLinks)}</ul>
      </nav>
    </aside>
    <main>
      <div class="banner" role="note">
        <strong>Stage 0 Documentation Portal:</strong> Lucy is an <strong>Android-only (Kotlin + Rust)</strong> rebuild. This preview server exposes Stage 0 architecture and audit records on port 3000 without implementing premature UI or mock financial behavior.
      </div>
      <article class="doc-card">
        ${
          errorMessage
            ? `<div class="error-box" role="alert"><h2>Document not found</h2><p>${escapeHtml(errorMessage)}</p><p><a href="/?doc=handoff">Return to Handoff</a></p></div>`
            : `<div class="doc-meta">Source file: <code>${escapeHtml(activeDoc.file)}</code></div>${contentHtml}`
        }
      </article>
    </main>
  </div>
</body>
</html>`;
}

export async function handleDocRequest(rootDir, docId) {
  const entry = findDocEntry(docId);
  if (!entry) {
    return {
      statusCode: 404,
      html: renderPage({
        activeDoc: null,
        contentHtml: '',
        statusCode: 404,
        errorMessage: `No document matches "${docId}".`,
      }),
    };
  }

  const safePath = resolveSafePath(rootDir, entry.file);
  const raw = await fs.readFile(safePath, 'utf8');
  const contentHtml = renderMarkdown(raw);
  return {
    statusCode: 200,
    html: renderPage({ activeDoc: entry, contentHtml, statusCode: 200 }),
  };
}
