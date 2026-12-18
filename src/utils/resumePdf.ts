import type { Resume } from '@/types'

export function resumePdfFileName(resume: Resume): string {
  const title = (resume.title || resume.content?.basicInfo?.name || '简历')
    .replace(/[\\/:*?"<>|]/g, '-')
    .trim()
  return `${title || '简历'}.pdf`
}

/**
 * Uses the system print engine instead of canvas rasterization. This preserves
 * Chinese glyph shaping and lets the user select "Save as PDF" in the dialog.
 */
export async function printPreviewAsPdf(element: HTMLElement, resume: Resume): Promise<void> {
  await document.fonts?.ready

  // A same-origin blank window is required so its document can be populated.
  const printWindow = window.open('', '_blank')
  if (!printWindow) throw new Error('浏览器阻止了打印窗口，请允许弹出窗口后重试')

  const styles = Array.from(document.querySelectorAll('link[rel="stylesheet"], style'))
    .map(node => node.outerHTML)
    .join('\n')
  const title = resumePdfFileName(resume).replace(/\.pdf$/i, '')

  printWindow.document.open()
  printWindow.document.write(`<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${escapeHtml(title)}</title>
${styles}
<style>
  @page { size: A4; margin: 0; }
  html, body { margin: 0; background: #fff; }
  body { font-family: "Microsoft YaHei", "PingFang SC", "Noto Sans CJK SC", Arial, sans-serif; -webkit-print-color-adjust: exact; print-color-adjust: exact; }
  .tpl-resume { box-sizing: border-box; width: 210mm; min-height: 297mm; max-width: none !important; margin: 0 !important; box-shadow: none !important; }
  .tpl-contact-empty, .tpl-photo-slot { display: none !important; }
  .tpl-identity-card { grid-template-columns: minmax(8rem, 0.9fr) minmax(0, 2fr) !important; }
  .tpl-body { display: block !important; }
  .tpl-skill-text { color: #1f2937 !important; }
  .tpl-skill-row { break-inside: avoid; page-break-inside: avoid; }
  @media print { .tpl-resume { box-shadow: none !important; } }
</style>
</head>
<body>${element.outerHTML}</body>
</html>`)
  printWindow.document.close()

  await new Promise<void>((resolve) => {
    printWindow.addEventListener('load', () => resolve(), { once: true })
    window.setTimeout(resolve, 300)
  })
  await printWindow.document.fonts?.ready
  printWindow.focus()
  printWindow.print()
}

/**
 * Browser-native PDF delivery. Chromium's print engine preserves Chinese fonts and
 * layout; users select "Save as PDF" in the system dialog instead of receiving a rasterized file.
 */
export async function downloadResumePdf(element: HTMLElement, resume: Resume): Promise<void> {
  return printPreviewAsPdf(element, resume)
}

function escapeHtml(value: string) {
  return value.replace(/[&<>'"]/g, character => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', "'": '&#39;', '"': '&quot;',
  }[character] || character))
}
