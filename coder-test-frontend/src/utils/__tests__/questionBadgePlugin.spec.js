// @vitest-environment jsdom
import { beforeEach, describe, expect, it } from 'vitest'
import { questionBadgePlugin } from '../questionBadgePlugin'

describe('questionBadgePlugin', () => {
  beforeEach(() => {
    document.body.innerHTML = ''
  })

  it('replaces difficulty and tag markers with styled badges', () => {
    document.body.innerHTML = `
      <ul>
        <li>1）如何用 Lua 脚本保证库存扣减的原子性？ [难度: 中等] [标签: Redis Lua 原子性]
          <ul><li>考察要点：EVAL 单线程执行语义</li></ul>
        </li>
      </ul>`

    questionBadgePlugin().viewerEffect({ markdownBody: document.body })

    const li = document.querySelector('li')
    expect(document.querySelectorAll('.q-badge').length).toBe(2)
    expect(document.querySelector('.q-difficulty').textContent).toBe('中等')
    expect(document.querySelector('.q-difficulty').classList.contains('medium')).toBe(true)
    expect(document.querySelector('.q-tag').textContent).toBe('Redis Lua 原子性')
    expect(li.textContent).not.toContain('[难度: 中等]')
    expect(li.textContent).not.toContain('[标签:')
    expect(li.textContent).toContain('考察要点：EVAL 单线程执行语义')
  })

  it('uses unknown difficulty class for unrecognized values', () => {
    document.body.innerHTML = '<ul><li>1）难题 [难度: 地狱]</li></ul>'

    questionBadgePlugin().viewerEffect({ markdownBody: document.body })

    expect(document.querySelector('.q-difficulty').classList.contains('unknown')).toBe(true)
  })

  it('skips markers inside code blocks', () => {
    document.body.innerHTML = '<ul><li>示例 <code>[难度: 中等] [标签: 代码]</code></li></ul>'

    questionBadgePlugin().viewerEffect({ markdownBody: document.body })

    expect(document.querySelectorAll('.q-badge').length).toBe(0)
  })

  it('is idempotent when viewerEffect runs repeatedly', () => {
    document.body.innerHTML = '<ul><li>1）题目 [难度: 困难] [标签: MySQL]</li></ul>'
    const plugin = questionBadgePlugin()

    plugin.viewerEffect({ markdownBody: document.body })
    plugin.viewerEffect({ markdownBody: document.body })

    expect(document.querySelectorAll('.q-badge').length).toBe(2)
  })
})
