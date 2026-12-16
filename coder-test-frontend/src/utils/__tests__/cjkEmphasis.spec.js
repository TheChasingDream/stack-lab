import MarkdownIt from 'markdown-it'
import { describe, expect, it } from 'vitest'
import { cjkEmphasisPlugin } from '../cjkEmphasis'

const md = new MarkdownIt({ html: false, linkify: true, breaks: true }).use(cjkEmphasisPlugin)

describe('cjkEmphasisPlugin', () => {
  it('renders bold wrapped with Chinese quotes inside CJK text', () => {
    const html = md.render('我会设计一道**"在线考试交卷时的答案防丢失"**关卡')
    expect(html).toContain('<strong>&quot;在线考试交卷时的答案防丢失&quot;</strong>')
    expect(html).not.toContain('**')
  })

  it('renders bold ending with full-width colon followed by CJK text', () => {
    const html = md.render('**技术能力分析：**你掌握了')
    expect(html).toContain('<strong>技术能力分析：</strong>')
    expect(html).not.toContain('**')
  })

  it('renders bold wrapped with Chinese book-title marks', () => {
    const html = md.render('重点看**《深入理解计算机系统》**这一章')
    expect(html).toContain('<strong>《深入理解计算机系统》</strong>')
  })

  it('still renders normal English emphasis', () => {
    expect(md.render('**bold** text')).toContain('<strong>bold</strong>')
  })

  it('does not turn identifiers with underscores into emphasis', () => {
    const html = md.render('字段 submit_status 保持不变')
    expect(html).toContain('submit_status')
    expect(html).not.toContain('<em>')
  })
})
