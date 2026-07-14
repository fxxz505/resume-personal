function escapeHtml(value: string): string {
  return value
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

/** Remove provider reasoning channels before they can be rendered as user-visible content. */
export function stripModelReasoning(value: string): string {
  return (value || '')
    .replace(/<think\b[^>]*>[\s\S]*?<\/think\s*>/gi, '')
    .replace(/<think\b[^>]*>[\s\S]*$/gi, '')
    .replace(/<analysis\b[^>]*>[\s\S]*?<\/analysis\s*>/gi, '')
    .replace(/<analysis\b[^>]*>[\s\S]*$/gi, '')
    .trim()
}

function renderInline(value: string): string {
  return value
    .replace(/`([^`]+)`/g, '<code>$1</code>')
    .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
    .replace(/\*([^*]+)\*/g, '<em>$1</em>')
}

/** Render the small Markdown subset AI replies use, after escaping all source HTML. */
export function renderMarkdown(value: string): string {
  const lines = escapeHtml(stripModelReasoning(value)).replace(/\r\n?/g, '\n').split('\n')
  const output: string[] = []
  let listType: 'ul' | 'ol' | null = null
  let codeLanguage = ''
  let codeLines: string[] = []

  const closeList = () => {
    if (listType) output.push(`</${listType}>`)
    listType = null
  }

  const closeCodeBlock = () => {
    if (codeLines.length || codeLanguage) {
      const languageClass = codeLanguage ? ` class="language-${codeLanguage}"` : ''
      output.push(`<pre><code${languageClass}>${codeLines.join('\n')}</code></pre>`)
    }
    codeLanguage = ''
    codeLines = []
  }

  for (const rawLine of lines) {
    const line = rawLine.trim()
    const fence = line.match(/^```([^`]*)$/)
    if (fence) {
      closeList()
      if (codeLanguage || codeLines.length) closeCodeBlock()
      else codeLanguage = fence[1].trim().replace(/[^a-zA-Z0-9_-]/g, '')
      continue
    }
    if (codeLanguage || codeLines.length) {
      codeLines.push(rawLine)
      continue
    }

    const heading = line.match(/^(#{1,6})\s+(.+)$/)
    // Chinese AI replies commonly omit the space after a list marker (for example, "1、内容").
    const unordered = line.match(/^(?:[-*+]|[\u2022\u00B7])\s*(.+)$/)
    const ordered = line.match(/^\d+[.)\u3001\uFF0E]\s*(.+)$/)
    if (heading) {
      closeList()
      const level = heading[1].length
      output.push(`<h${level}>${renderInline(heading[2])}</h${level}>`)
    } else if (/^(---|\*\*\*|___)$/.test(line)) {
      closeList()
      output.push('<hr>')
    } else if (unordered || ordered) {
      const nextType = unordered ? 'ul' : 'ol'
      if (listType !== nextType) {
        closeList()
        listType = nextType
        output.push(`<${listType}>`)
      }
      output.push(`<li>${renderInline((unordered || ordered)![1])}</li>`)
    } else if (!line) {
      closeList()
    } else {
      closeList()
      output.push(`<p>${renderInline(rawLine)}</p>`)
    }
  }
  closeCodeBlock()
  closeList()
  return output.join('')
}
