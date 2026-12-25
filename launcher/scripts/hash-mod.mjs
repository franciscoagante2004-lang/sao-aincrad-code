import crypto from 'crypto';
import fs from 'fs';
import path from 'path';

const target = process.argv[2];
if (!target || !fs.existsSync(target)) {
  console.error('Uso: node scripts/hash-mod.mjs <caminho-para-o-mod.jar>');
  process.exit(1);
}

const absPath = path.resolve(target);
const data = fs.readFileSync(absPath);
const sha256 = crypto.createHash('sha256').update(data).digest('hex');
const fileName = path.basename(absPath);

console.log(
  JSON.stringify(
    {
      fileName,
      sizeBytes: data.length,
      sha256,
    },
    null,
    2
  )
);
