import { createReadStream } from 'node:fs';
import fs from 'node:fs/promises';
import http from 'node:http';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { handleDocRequest } from './lib/docsServer.mjs';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const DEFAULT_PORT = Number(process.env.DEFAULT_APP_PORT || 3000);
const envPort = Number(process.env.PORT || 0);
const nginxPort = Number(process.env.NGINX_PORT || 8080);
const PORT = envPort && envPort !== nginxPort ? envPort : DEFAULT_PORT;
const HOST = process.env.HOST || '0.0.0.0';
const APK_DOWNLOAD_ROUTE = '/download/Lucy-debug.apk';
const APK_DOWNLOAD_FILENAME = 'Lucy-debug.apk';
const APK_FILE_PATH = path.resolve(__dirname, 'app/build/outputs/apk/debug/app-debug.apk');

const server = http.createServer(async (req, res) => {
  try {
    const url = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`);

    if (url.pathname === '/health') {
      res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
      res.end(JSON.stringify({ status: 'ok', stage: 0, target: 'android-kotlin-rust' }));
      return;
    }

    if (url.pathname === '/favicon.ico') {
      res.writeHead(204);
      res.end();
      return;
    }

    if (url.pathname === APK_DOWNLOAD_ROUTE) {
      if (req.method !== 'GET' && req.method !== 'HEAD') {
        res.writeHead(405, {
          Allow: 'GET, HEAD',
          'Content-Type': 'text/plain; charset=utf-8',
        });
        res.end('Method not allowed');
        return;
      }

      let stats;
      try {
        stats = await fs.lstat(APK_FILE_PATH);
      } catch (err) {
        if (err && err.code === 'ENOENT') {
          res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
          res.end('APK not found');
          return;
        }
        throw err;
      }

      if (stats.isSymbolicLink() || !stats.isFile()) {
        res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
        res.end('APK not found');
        return;
      }

      const headers = {
        'Content-Type': 'application/vnd.android.package-archive',
        'Content-Disposition': `attachment; filename="${APK_DOWNLOAD_FILENAME}"`,
        'Content-Length': String(stats.size),
        'Cache-Control': 'no-store',
        'X-Content-Type-Options': 'nosniff',
      };

      if (req.method === 'HEAD') {
        res.writeHead(200, headers);
        res.end();
        return;
      }

      const stream = createReadStream(APK_FILE_PATH);
      stream.on('open', () => {
        res.writeHead(200, headers);
        stream.pipe(res);
      });
      stream.on('error', (streamErr) => {
        console.error('Failed to stream APK:', streamErr);
        if (!res.headersSent) {
          res.writeHead(500, { 'Content-Type': 'text/plain; charset=utf-8' });
          res.end('Failed to read APK');
        } else {
          res.destroy(streamErr);
        }
      });
      res.on('close', () => {
        if (!stream.destroyed) {
          stream.destroy();
        }
      });
      return;
    }

    if (url.pathname !== '/') {
      res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
      res.end('Not found');
      return;
    }

    const docId = url.searchParams.get('doc') || 'handoff';
    const result = await handleDocRequest(__dirname, docId);
    res.writeHead(result.statusCode, { 'Content-Type': 'text/html; charset=utf-8' });
    res.end(result.html);
  } catch (err) {
    console.error('Failed to serve Stage 0 document:', err);
    res.writeHead(500, { 'Content-Type': 'text/plain; charset=utf-8' });
    res.end('Internal server error');
  }
});

server.listen(PORT, HOST, () => {
  console.log(`Lucy Stage 0 documentation viewer listening on http://${HOST}:${PORT}`);
});
