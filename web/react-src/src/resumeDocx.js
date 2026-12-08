// Harvard résumé as a real Word (.docx) file. Ported from the harvard-resume project (src/render/docx/buildDocx.ts).
// app.js builds ONE "view" object (name, contact links, sections) and uses it for the HTML preview AND this Word file,
// so both look the same. Java saves the data; this file only draws it.
import { AlignmentType, BorderStyle, Document, ExternalHyperlink, LevelFormat, LineRuleType, Packer, Paragraph, TabStopType, TextRun } from 'docx';

// The Harvard template's measurements in points (same numbers as the preview CSS in app.css)
const PAGE = { widthPt: 595.28, heightPt: 841.89, marginPt: 43.2 };   // A4, 0.6 inch margins
const FONT = { bodyPt: 11, namePt: 18, headingPt: 11, lineHeight: 1.2 };
const SPACE = { contactAfterNamePt: 2, sectionBeforePt: 10, headingRulePt: 0.75, headingAfterPt: 4, entryGapPt: 6, bulletIndentPt: 14 };

const tw = pt => Math.round(pt * 20);     // Word measures in twentieths of a point
const half = pt => Math.round(pt * 2);    // font sizes in half-points
const FONT_NAME = 'Times New Roman';
const CONTENT_WIDTH = tw(PAGE.widthPt - 2 * PAGE.marginPt);
const RIGHT_TAB = [{ type: TabStopType.RIGHT, position: CONTENT_WIDTH }];
const BULLETS = 'harvard-bullets';
const exactLine = (fontPt, multiple = FONT.lineHeight) => ({ line: tw(fontPt * multiple), lineRule: LineRuleType.EXACT });

/** "Left text ⇥ right text" on one line, using a right tab stop (never a table: tables confuse ATS). */
function splitLine(left, right, { gapBeforePt = 0, keepNext = false } = {}) {
  return new Paragraph({ tabStops: RIGHT_TAB, spacing: { before: tw(gapBeforePt) }, keepNext, keepLines: true,
    children: right ? [...left, new TextRun({ text: `\t${right}` })] : left });
}
function link(text, href, italics = false) {
  const run = new TextRun({ text, italics });
  return href ? new ExternalHyperlink({ link: href, children: [run] }) : run;
}
function entryParagraphs(entry, first) {
  const { heading, sub } = entry;
  const out = [];
  const headLeft = [new TextRun({ text: heading.left, bold: true })];
  if (heading.leftExtra) headLeft.push(new TextRun({ text: ' | ' }), new TextRun({ text: heading.leftExtra, italics: true }));
  out.push(splitLine(headLeft, heading.right, { gapBeforePt: first ? 0 : SPACE.entryGapPt, keepNext: Boolean(sub || entry.lines.length || entry.bullets.length) }));
  if (sub && (sub.left || sub.right)) out.push(splitLine([link(sub.left, sub.href, true)], sub.right, { keepNext: entry.lines.length + entry.bullets.length > 0 }));
  for (const line of entry.lines) out.push(new Paragraph({ children: [new TextRun(line)] }));
  for (const b of entry.bullets) out.push(new Paragraph({ numbering: { reference: BULLETS, level: 0 }, children: [new TextRun(b)] }));
  return out;
}

function buildDocument(view) {
  const children = [];
  if (view.name) children.push(new Paragraph({ alignment: AlignmentType.CENTER, spacing: exactLine(FONT.namePt, 1.15),
    children: [new TextRun({ text: view.name, bold: true, size: half(FONT.namePt) })] }));
  if (view.contact.length) {
    const parts = [];
    view.contact.forEach((c, i) => { if (i > 0) parts.push(new TextRun(' | ')); parts.push(link(c.text, c.href)); });
    children.push(new Paragraph({ alignment: AlignmentType.CENTER, spacing: { before: tw(SPACE.contactAfterNamePt) }, children: parts }));
  }
  for (const sec of view.sections) {
    children.push(new Paragraph({
      keepNext: true,   // never leave a heading alone at the bottom of a page
      spacing: { before: tw(SPACE.sectionBeforePt), after: tw(SPACE.headingAfterPt) },
      border: { bottom: { style: BorderStyle.SINGLE, size: Math.round(SPACE.headingRulePt * 8), color: '000000', space: 1 } },
      children: [new TextRun({ text: sec.title, bold: true, size: half(FONT.headingPt), characterSpacing: tw(FONT.headingPt * 0.04) })]
    }));
    if (sec.kind === 'skills') {
      for (const row of sec.rows) children.push(new Paragraph({ children: [...(row.label ? [new TextRun({ text: `${row.label}: `, bold: true })] : []), new TextRun(row.items)] }));
    } else {
      sec.entries.forEach((e, i) => children.push(...entryParagraphs(e, i === 0)));
    }
  }
  return new Document({
    title: view.name ? `${view.name} – Resume` : 'Resume', creator: view.name || 'Campusly', description: 'Resume',
    styles: { default: { document: { run: { font: FONT_NAME, size: half(FONT.bodyPt), color: '000000' }, paragraph: { spacing: { ...exactLine(FONT.bodyPt), before: 0, after: 0 } } } } },
    numbering: { config: [{ reference: BULLETS, levels: [{ level: 0, format: LevelFormat.BULLET, text: '•', alignment: AlignmentType.LEFT,
      style: { paragraph: { indent: { left: tw(SPACE.bulletIndentPt + 2), hanging: tw(10) } }, run: { font: FONT_NAME } } }] }] },
    sections: [{ properties: { page: { size: { width: tw(PAGE.widthPt), height: tw(PAGE.heightPt) },
      margin: { top: tw(PAGE.marginPt), bottom: tw(PAGE.marginPt), left: tw(PAGE.marginPt), right: tw(PAGE.marginPt) } } }, children }]
  });
}

/** view (built by app.js) -> Blob of a .docx file. */
export function resumeDocxBlob(view) {
  return Packer.toBlob(buildDocument(view));
}
