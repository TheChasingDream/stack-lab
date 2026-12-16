import { describe, expect, it } from 'vitest'
import { normalizeMermaid } from '../mermaidPlugin'

describe('normalizeMermaid', () => {
  it('reverses a labeled left arrow and swaps endpoints', () => {
    const src = 'flowchart TD\n  A["客户端"] <--|"请求"| B["服务端"]'
    expect(normalizeMermaid(src)).toBe(
      'flowchart TD\n  B["服务端"] -->|"请求"| A["客户端"]'
    )
  })

  it('reverses o-- and x-- arrows', () => {
    expect(normalizeMermaid('flowchart TD\n  A o-- B')).toBe('flowchart TD\n  B --o A')
    expect(normalizeMermaid('flowchart TD\n  A x-- B')).toBe('flowchart TD\n  B --x A')
  })

  it('keeps arrows inside quoted node labels untouched', () => {
    const src = 'flowchart TD\n  A["a<--b"] --> B["c"]'
    expect(normalizeMermaid(src)).toBe(src)
  })

  it('keeps paired arrows untouched', () => {
    const src = 'flowchart TD\n  A["甲"] <--> B["乙"]'
    expect(normalizeMermaid(src)).toBe(src)
  })

  it('leaves sequenceDiagram untouched', () => {
    const src = 'sequenceDiagram\n  A->>B: 请求'
    expect(normalizeMermaid(src)).toBe(src)
  })
})
