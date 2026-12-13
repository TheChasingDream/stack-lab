/**
 * ByteMD 的 mermaid 插件（自研，替代 @bytemd/plugin-mermaid）
 *
 * 为什么不用官方插件：
 * 1. 官方插件在 mermaid 语法非法时，会把 mermaid 自带的"炸弹报错图"直接画进页面，
 *    报告里出现一个红色报错框，非常破坏观感；它的 catch 是空的，不做任何兜底。
 * 2. 官方插件内部自带一份打包好的 mermaid，再单独 import mermaid 会出现两份副本。
 *
 * 做法：先 parse 校验，非法就不渲染（mermaid 10.x 没有 suppressErrorRendering 配置，
 * 只有不调用 render 才能避免报错图），改为折叠展示原始代码。
 */

const FALLBACK_TITLE = '图表渲染失败，点击查看代码'

/** 用 DOM API 构造兜底节点，避免把模型生成的内容当 HTML 解析 */
const buildFallback = (source, error) => {
  const details = document.createElement('details')
  details.className = 'mermaid-fallback'

  const summary = document.createElement('summary')
  summary.textContent = FALLBACK_TITLE
  details.appendChild(summary)

  if (error?.message) {
    const reason = document.createElement('p')
    reason.className = 'mermaid-fallback-reason'
    reason.textContent = `原因：${String(error.message).split('\n')[0]}`
    details.appendChild(reason)
  }

  const pre = document.createElement('pre')
  const code = document.createElement('code')
  code.textContent = source
  pre.appendChild(code)
  details.appendChild(pre)

  return details
}

export function mermaidPlugin() {
  let mermaid = null

  return {
    viewerEffect({ markdownBody }) {
      const els = markdownBody.querySelectorAll('pre>code.language-mermaid')
      if (els.length === 0) return

      ;(async () => {
        if (!mermaid) {
          const mod = await import('mermaid')
          mermaid = mod.default
          mermaid.initialize({ startOnLoad: false, securityLevel: 'strict' })
        }

        let index = 0
        for (const el of Array.from(els)) {
          const pre = el.parentElement
          const source = el.textContent || ''
          const container = document.createElement('div')
          container.className = 'bytemd-mermaid'
          container.style.lineHeight = 'initial'
          pre.replaceWith(container)
          index += 1

          try {
            // 先校验：非法时直接抛错，不调用 render，避免 mermaid 画出报错图
            await mermaid.parse(source)
            const { svg } = await mermaid.render(
              `bytemd-mermaid-${Date.now()}-${index}`,
              source,
              container
            )
            container.innerHTML = svg
          } catch (error) {
            // render 失败时容器里可能已经被 mermaid 塞了报错图，整体替换掉
            container.replaceWith(buildFallback(source, error))
          }
        }
      })()
    }
  }
}
