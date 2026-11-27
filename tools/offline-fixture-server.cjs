// Development-only HTTP fixture for the process-restart instrumentation probe.
// No server or media fixture is included in the application APK.
const http = require('node:http');
const fs = require('node:fs');
const path = require('node:path');
const sample = fs.readFileSync(path.join(__dirname, '../app/src/androidTest/assets/sample.mp4'));
const free = Buffer.alloc(8 * 1024 * 1024);
free.writeUInt32BE(free.length, 0); free.write('free', 4);
const data = Buffer.concat([sample, free]);
let ranges = [];
const server = http.createServer((req, res) => {
  if (req.url === '/stats') { res.end(JSON.stringify({ ranges })); return; }
  if (req.url === '/reset-stats') { ranges = []; res.end('ok'); return; }
  const range = /bytes=(\d+)-(\d*)/.exec(req.headers.range || '');
  const start = range ? Number(range[1]) : 0;
  const end = range && range[2] ? Math.min(Number(range[2]), data.length - 1) : data.length - 1;
  if (req.method !== 'HEAD') ranges.push(start);
  res.writeHead(range ? 206 : 200, { 'Content-Type': 'video/mp4', 'Content-Length': end - start + 1,
    'Accept-Ranges': 'bytes', ...(range ? { 'Content-Range': `bytes ${start}-${end}/${data.length}` } : {}) });
  if (req.method === 'HEAD') { res.end(); return; }
  let at = start;
  const timer = setInterval(() => {
    if (res.destroyed) { clearInterval(timer); return; }
    const next = Math.min(at + 8192, end + 1);
    res.write(data.subarray(at, next)); at = next;
    if (at > end) { clearInterval(timer); res.end(); }
  }, 5);
  res.on('close', () => clearInterval(timer));
});
server.listen(0, '127.0.0.1', () => {
  fs.writeFileSync(process.argv[2], JSON.stringify({ port: server.address().port, pid: process.pid }));
});
