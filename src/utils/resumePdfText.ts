type PdfTextItem = {
  str?: string
  hasEOL?: boolean
  transform?: number[]
}

type PositionedText = {
  text: string
  x: number
  y: number
  order: number
  hasEOL: boolean
}

/** Rebuild visual lines without globally reordering multi-column PDF content. */
export function joinPdfTextItems(items: PdfTextItem[]): string {
  const lines: PositionedText[][] = []
  let current: PositionedText[] = []
  let currentY: number | null = null

  const flush = () => {
    if (!current.length) return
    lines.push(current)
    current = []
    currentY = null
  }

  items.forEach((item, order) => {
    const text = item.str?.trim()
    if (!text) return
    const x = Number(item.transform?.[4] || 0)
    const y = Number(item.transform?.[5] || 0)
    if (currentY !== null && Math.abs(y - currentY) > 2.5) flush()
    current.push({ text, x, y, order, hasEOL: Boolean(item.hasEOL) })
    currentY = currentY === null ? y : (currentY * (current.length - 1) + y) / current.length
    if (item.hasEOL) flush()
  })
  flush()

  return lines
    .map(line => line
      .sort((a, b) => a.x === b.x ? a.order - b.order : a.x - b.x)
      .map(item => item.text)
      .join('')
      .replace(/\s+/g, ' ')
      .trim())
    .filter(Boolean)
    .join('\n')
}
