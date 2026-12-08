// Bundles src/main.jsx (React + motion + three.js + our components) into ../dist.
// Run: npm run build   (or: npm run watch while developing)
import * as esbuild from 'esbuild';

const options = {
  entryPoints: ['src/main.jsx'],
  bundle: true,
  format: 'esm',
  minify: true,
  sourcemap: false,
  jsx: 'automatic',
  loader: { '.js': 'jsx', '.jsx': 'jsx' },
  define: { 'process.env.NODE_ENV': '"production"' },
  target: ['es2020'],
  outfile: '../dist/campusly-react.js',
  external: ['buffer'],   // docx only needs Node's buffer for images in Node; never used in the browser
  logLevel: 'info'
};

// the hub galaxy is a second, small bundle
const docx = { ...options, entryPoints: ['src/resumeDocx.js'], outfile: '../dist/resume-docx.js' };
const disc = { ...options, entryPoints: ['src/hubDisc.jsx'], outfile: '../dist/hub-disc.js' };

if (process.argv.includes('--watch')) {
  const ctx = await esbuild.context(options);
  await ctx.watch();
  await (await esbuild.context(disc)).watch();
  await (await esbuild.context(docx)).watch();
} else {
  await esbuild.build(options);
  await esbuild.build(disc);
  await esbuild.build(docx);
}
