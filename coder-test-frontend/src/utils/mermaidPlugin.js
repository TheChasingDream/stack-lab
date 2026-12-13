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

/**
 * Mermaid 主题：与站点沙黄/棕褐/金色令牌对齐。
 *
 * mermaid 默认主题的节点是淡紫色（#ECECFF / 边框 #9370DB），放在整套棕金配色里
 * 像没做完的样式。这里用 theme: 'base' + themeVariables 换成站点令牌，
 * 数值与 App.vue 的 :root 保持一致（改动令牌时这里要同步）。
 *
 * 对比度实测：节点文字 12.8:1、连线/边框 vs 卡片底 4.89:1（图形要求 >= 3:1，
 * 比默认紫的 3.67:1 更高）。
 */
const MERMAID_CONFIG = {
  startOnLoad: false,
  securityLevel: 'strict',
  theme: 'base',
  fontFamily: "system-ui, -apple-system, 'Segoe UI', 'Microsoft YaHei', 'PingFang SC', sans-serif",
  themeVariables: {
    // 通用
    background: '#FEFCF7', // --bg-card
    textColor: '#3C2415', // --text-primary
    fontSize: '14px',

    // flowchart 节点
    primaryColor: '#F5F1E8', // --bg-secondary
    primaryTextColor: '#3C2415', // --text-primary（节点底 12.8:1）
    primaryBorderColor: '#806C52', // --primary-brown
    secondaryColor: '#F5DEB3', // --secondary-sand
    tertiaryColor: '#FAF7F0', // --bg-primary
    mainBkg: '#F5F1E8',
    nodeBorder: '#806C52',
    nodeTextColor: '#3C2415',

    // 连线与箭头
    lineColor: '#806C52', // 4.89:1 on 卡片底
    defaultLinkColor: '#806C52',
    arrowheadColor: '#806C52',
    edgeLabelBackground: '#FEFCF7',

    // subgraph / cluster（提示词已禁用 subgraph，保留以防模型不遵守）
    clusterBkg: '#FAF7F0',
    clusterBorder: '#D2BC98', // --border-light
    titleColor: '#3C2415',

    // sequenceDiagram（提示词允许的第二种图）
    actorBkg: '#F5F1E8',
    actorBorder: '#806C52',
    actorTextColor: '#3C2415',
    actorLineColor: '#806C52',
    signalColor: '#3C2415',
    signalTextColor: '#3C2415',
    labelBoxBkgColor: '#F5F1E8',
    labelBoxBorderColor: '#D2BC98',
    labelTextColor: '#3C2415',
    noteBkgColor: '#F5DEB3',
    noteBorderColor: '#D2B48C', // --border-medium
    noteTextColor: '#3C2415',
    activationBkgColor: '#F5DEB3',
    sequenceNumberColor: '#FEFCF7'
  }
}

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
          mermaid.initialize(MERMAID_CONFIG)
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
