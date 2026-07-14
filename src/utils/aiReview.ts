export type DiffSegment = { type: 'unchanged' | 'added' | 'removed'; text: string }

export type ResumeClaimRisk = {
  category: 'metric' | 'technology' | 'credential'
  value: string
  message: string
}

const TECHNOLOGY_PATTERN = /\b(?:React|Vue(?:\.js)?\d*|Angular|TypeScript|JavaScript|Java|Python|Go|Rust|Spring\s*Boot|Node\.js|Docker|Kubernetes|MySQL|PostgreSQL|Redis|Git|Linux|AWS|Azure|Flutter|Android|iOS)\b/gi
const METRIC_PATTERN = /(?:\d+(?:\.\d+)?\s*(?:%|万|亿|倍|人|次|个|天|小时|分钟|ms|秒|元|万元|亿元|QPS|TPS|DAU|MAU))/gi
const CREDENTIAL_PATTERN = /[^，。；;\n]{0,18}(?:一等奖|二等奖|三等奖|金奖|银奖|铜奖|冠军|亚军|季军|省级|国家级|专利|软著|认证|证书)[^，。；;\n]{0,18}/g

function tokenize(text: string): string[] {
  return text.match(/[A-Za-z]+(?:[.#+-]?\d*)*|\d+(?:\.\d+)?%?|[\u3400-\u9fff]+|\s+|[^\s]/g) || []
}

/** Build a compact LCS-based text diff without sending resume content anywhere. */
export function buildWordDiff(before: string, after: string): DiffSegment[] {
  const left = tokenize(before)
  const right = tokenize(after)
  const table = Array.from({ length: left.length + 1 }, () => new Uint16Array(right.length + 1))

  for (let i = left.length - 1; i >= 0; i--) {
    for (let j = right.length - 1; j >= 0; j--) {
      table[i][j] = left[i] === right[j]
        ? table[i + 1][j + 1] + 1
        : Math.max(table[i + 1][j], table[i][j + 1])
    }
  }

  const raw: DiffSegment[] = []
  let i = 0
  let j = 0
  while (i < left.length || j < right.length) {
    if (i < left.length && j < right.length && left[i] === right[j]) {
      raw.push({ type: 'unchanged', text: left[i] })
      i++
      j++
    } else if (j < right.length && (i === left.length || table[i][j + 1] >= table[i + 1][j])) {
      raw.push({ type: 'added', text: right[j++] })
    } else {
      raw.push({ type: 'removed', text: left[i++] })
    }
  }

  return raw.reduce<DiffSegment[]>((segments, segment) => {
    const last = segments[segments.length - 1]
    if (last?.type === segment.type) last.text += segment.text
    else segments.push({ ...segment })
    return segments
  }, [])
}

function newMatches(before: string, after: string, pattern: RegExp): string[] {
  const original = new Set((before.match(pattern) || []).map(item => item.trim().toLowerCase()))
  return [...new Set((after.match(pattern) || []).map(item => item.trim()))]
    .filter(item => item && !original.has(item.toLowerCase()))
}

/** Flag facts commonly hallucinated by a model so the user must verify them before applying. */
export function findUnverifiedResumeClaims(before: string, after: string): ResumeClaimRisk[] {
  return [
    ...newMatches(before, after, METRIC_PATTERN).map(value => ({
      category: 'metric' as const,
      value,
      message: `新增量化数据“${value}”，请确认有真实依据。`,
    })),
    ...newMatches(before, after, TECHNOLOGY_PATTERN).map(value => ({
      category: 'technology' as const,
      value,
      message: `新增技术“${value}”，请确认你确实使用过。`,
    })),
    ...newMatches(before, after, CREDENTIAL_PATTERN).map(value => ({
      category: 'credential' as const,
      value,
      message: `新增奖项或资质“${value}”，请核对名称与级别。`,
    })),
  ]
}

