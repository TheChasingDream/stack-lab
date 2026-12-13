/**
 * ByteMD 插件：把面试题里的 `[难度: 中等] [标签: Redis Lua 原子性]` 渲染成徽章。
 *
 * 背景：面试题由 AI 以 Markdown 输出，难度与标签是行内纯文本，和题干混排在一起
 * （"- 1）为什么 ZSET 比…？ [难度: 中等] [标签: Redis ZSET 过期]"），读起来像
 * 脏数据。这里在 bytemd 渲染完成后遍历文本节点，把它们换成有样式的徽章。
 *
 * 为什么不用 markdown-it 插件：bytemd 的 Viewer 只暴露 viewerEffect，
 * 在渲染后处理 DOM 更直接；且用 createElement + textContent 构造节点，
 * 不把模型生成的内容当 HTML 解析。
 *
 * 难度按"描边 → 金描边 → 实心"三级区分，不只靠色相（色弱友好），
 * 与 App.vue 里全局 el-tag 的分级方式一致。
 */

const META_RE = /\[(难度|标签):\s*([^\]]+)\]/g

/** 难度 → class 映射；未知难度走默认描边样式 */
const DIFFICULTY_CLASS = {
  简单: 'easy',
  中等: 'medium',
  困难: 'hard'
}

/** 构造单个徽章节点 */
const buildBadge = (kind, value) => {
  const span = document.createElement('span')
  if (kind === '难度') {
    span.className = `q-badge q-difficulty ${DIFFICULTY_CLASS[value.trim()] || 'unknown'}`
  } else {
    span.className = 'q-badge q-tag'
  }
  span.textContent = value.trim()
  return span
}

/** 把一个文本节点里所有 [难度: x] [标签: y] 替换成徽章，原地返回新片段 */
const replaceInTextNode = (node) => {
  const text = node.nodeValue
  META_RE.lastIndex = 0
  if (!META_RE.test(text)) return null

  META_RE.lastIndex = 0
  const frag = document.createDocumentFragment()
  let lastIndex = 0
  let match

  while ((match = META_RE.exec(text)) !== null) {
    if (match.index > lastIndex) {
      frag.appendChild(document.createTextNode(text.slice(lastIndex, match.index)))
    }
    frag.appendChild(buildBadge(match[1], match[2]))
    lastIndex = match.index + match[0].length
  }
  if (lastIndex < text.length) {
    frag.appendChild(document.createTextNode(text.slice(lastIndex)))
  }
  return frag
}

export function questionBadgePlugin() {
  return {
    viewerEffect({ markdownBody }) {
      // 只处理面试题列表：题号用中文括号（如 "1）"），且带难度/标签
      const candidates = markdownBody.querySelectorAll('li')
      if (candidates.length === 0) return

      candidates.forEach((li) => {
        // 已处理过的跳过（viewerEffect 可能因内容变化重复触发）
        if (li.querySelector('.q-badge')) return

        // 只遍历直接文本节点与行内元素里的文本，跳过代码块与"考察要点"子列表
        const walker = document.createTreeWalker(li, NodeFilter.SHOW_TEXT, {
          acceptNode(node) {
            const parent = node.parentElement
            if (!parent) return NodeFilter.FILTER_REJECT
            // 代码块里的内容不处理，避免破坏代码展示
            if (parent.closest('pre, code')) return NodeFilter.FILTER_REJECT
            // 只处理本 li 自己的文本：嵌套子列表（"考察要点"）的 closest('li')
            // 会是那个子 li，不等于当前 li，因此被拒绝
            if (parent.closest('li') !== li) return NodeFilter.FILTER_REJECT
            return NodeFilter.FILTER_ACCEPT
          }
        })

        const textNodes = []
        let current
        while ((current = walker.nextNode())) textNodes.push(current)

        textNodes.forEach((node) => {
          const frag = replaceInTextNode(node)
          if (frag) node.replaceWith(frag)
        })
      })
    }
  }
}
