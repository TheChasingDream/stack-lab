/**
 * 中英文混排下的强调符号（`**` / `*`）修正。
 *
 * ## 问题
 *
 * markdown-it 与 remark（micromark）都遵循 CommonMark 的 flanking 规则：
 * `**` 后面紧跟标点时，它**前面必须是空白或标点**才能开启加粗；收尾同理。
 *
 * 这条规则是按英文"单词由空格分隔"设计的。中文没有空格，于是下面这些
 * 在中文里完全正常的写法全部失效，`**` 被原样输出：
 *
 *     我会设计一道**"在线考试交卷时的答案防丢失"**关卡
 *     **技术能力分析：**你掌握了
 *     重点看**《深入理解计算机系统》**这一章
 *
 * 实测（markdown-it 15 / micromark 均如此）：
 *
 * | 写法                     | 结果 |
 * | ------------------------ | ---- |
 * | `一道**中文**关卡`       | OK   |
 * | `一道**"中文"**关卡`     | FAIL |
 * | `一道**《书名》**关卡`   | FAIL |
 * | `一道**（括号）**关卡`   | FAIL |
 * | `一道 **"带空格"** 关卡` | OK   |
 *
 * AI 生成的中文内容里 `**"..."**`、`**xxx：**` 极常见，不修就会满屏星号。
 *
 * ## 修法
 *
 * 判定前后字符时，把 CJK 字符也算作"标点"——中文没有词边界，
 * 汉字两侧本来就该允许强调符号紧贴。
 *
 * **只放宽 `*`，不动 `_`**：下划线在技术文本里大量出现在标识符中
 * （`submit_status`、`student_answer`），放宽会把标识符拆成强调。
 */

const CJK_RE = /[\u2E80-\u9FFF\uF900-\uFAFF\uFE30-\uFE4F\uFF00-\uFFEF]/
const WHITESPACE_RE = /\s/
const PUNCTUATION_RE = /[\p{P}\p{S}]/u

/** 判定一个字符在 flanking 规则里算不算"可紧贴"（标点或 CJK） */
function isPunctLike(char) {
  return PUNCTUATION_RE.test(char) || CJK_RE.test(char)
}

/** 取 index 之前的一个完整码点（处理代理对），越界返回空格 */
function charBefore(src, index) {
  if (index <= 0) return ' '
  const code = src.charCodeAt(index - 1)
  // 低代理项：往前再取一个字符拼成完整码点
  if (code >= 0xdc00 && code <= 0xdfff && index >= 2) {
    const high = src.charCodeAt(index - 2)
    if (high >= 0xd800 && high <= 0xdbff) return src.slice(index - 2, index)
  }
  return src[index - 1]
}

/** 取 index 处的一个完整码点（处理代理对），越界返回空格 */
function charAt(src, index, max) {
  if (index >= max) return ' '
  const code = src.charCodeAt(index)
  if (code >= 0xd800 && code <= 0xdbff && index + 1 < max) {
    const low = src.charCodeAt(index + 1)
    if (low >= 0xdc00 && low <= 0xdfff) return src.slice(index, index + 2)
  }
  return src[index]
}

/**
 * markdown-it 插件：让 CJK 字符两侧的 `*` 能正常加粗/斜体。
 *
 * 覆盖 `md.inline.State` 的 `scanDelims`，在原生判定之外补一次
 * "把 CJK 视为标点"的判定，两者取或——原生已通过的不受影响。
 *
 * 用在流式讲解页（`Challenge.vue`）。
 */
export function cjkEmphasisPlugin(md) {
  const BaseState = md.inline.State

  class CjkState extends BaseState {
    scanDelims(start, canSplitWord) {
      const result = super.scanDelims(start, canSplitWord)

      // 只放宽 *（码点 42），下划线原样交给原生规则
      if (this.src.charCodeAt(start) !== 42) return result
      if (result.can_open && result.can_close) return result

      const max = this.posMax
      let end = start
      while (end < max && this.src.charCodeAt(end) === 42) end++

      const prev = charBefore(this.src, start)
      const next = charAt(this.src, end, max)

      const lastIsSpace = WHITESPACE_RE.test(prev)
      const nextIsSpace = WHITESPACE_RE.test(next)
      const lastIsPunct = isPunctLike(prev)
      const nextIsPunct = isPunctLike(next)

      const leftFlanking = !nextIsSpace && (!nextIsPunct || lastIsSpace || lastIsPunct)
      const rightFlanking = !lastIsSpace && (!lastIsPunct || nextIsSpace || nextIsPunct)

      return {
        can_open: result.can_open || leftFlanking,
        can_close: result.can_close || rightFlanking,
        length: result.length
      }
    }
  }

  md.inline.State = CjkState
}

// ---------------------------------------------------------------------------
// remark 侧
// ---------------------------------------------------------------------------

/**
 * remark 插件：把 micromark 因 flanking 规则漏掉的 `**...**` / `*...*` 补成强调节点。
 *
 * 报告页走 ByteMD Viewer（内部 remark + micromark），没有 markdown-it 那样的
 * `scanDelims` 可覆盖。micromark 的 `attention` 构造注册在码点 42/95 上，
 * 试图用扩展覆盖它不生效（实测：扩展能写进 `micromarkExtensions`，
 * 但构造从不被调用），而复用它的 `resolveAll` 又要依赖
 * `micromark-core-commonmark` 这个间接依赖。
 *
 * 所以改在 mdast 层补：micromark 已经把能识别的强调都转成节点了，
 * 留在 text 节点里的 `**` 恰好就是 flanking 失败的那些，逐个补成 strong/em 即可。
 *
 * 判定条件与 markdown-it 侧一致（把 CJK 视为标点），因此 `a * b * c`、
 * `3 * 4 * 5` 这类前后带空格的写法不会被误判成强调。
 *
 * 已知局限：micromark 会把转义的 `\*\*` 还原成 text 节点里的 `**`，
 * 此时无法与真正的强调符号区分，会被补成加粗。AI 生成的中文技术报告里
 * 几乎不出现转义星号，且失败表现只是"本该显示字面量 `**` 的地方变成了加粗"，
 * 影响远小于"整段加粗失效、满屏星号"。
 *
 * 用法（ByteMD 插件）：`{ remark: (processor) => processor.use(remarkCjkEmphasis) }`
 */
export function remarkCjkEmphasis() {
  return (tree) => {
    visitChildren(tree)
  }
}

function visitChildren(node) {
  if (!node || !Array.isArray(node.children)) return

  const result = []
  for (const child of node.children) {
    // 只处理 text 节点：code / inlineCode / html 等天然不受影响
    if (child.type === 'text' && child.value.includes('*')) {
      result.push(...splitEmphasis(child))
    } else {
      visitChildren(child)
      result.push(child)
    }
  }
  node.children = result
}

// 匹配 **内容** 或 *内容*；内容不允许含星号或换行（跨行的交给原生规则）
const EMPHASIS_RE = /(\*\*)([^*\n]+?)\*\*|\*([^*\n]+?)\*/g

/**
 * 把一个 text 节点按强调符号切成 [text, strong, text, em, ...]。
 * flanking 判定不通过的片段保持原样，未配对的星号也原样保留。
 */
function splitEmphasis(node) {
  const source = node.value
  const nodes = []
  let lastIndex = 0

  EMPHASIS_RE.lastIndex = 0
  let match
  while ((match = EMPHASIS_RE.exec(source)) !== null) {
    const isStrong = Boolean(match[1])
    const markerLength = isStrong ? 2 : 1
    const openIndex = match.index
    const closeIndex = match.index + match[0].length - markerLength

    // 开启：标记前一个字符 + 标记后第一个字符
    const prev = openIndex === 0 ? ' ' : source[openIndex - 1]
    const afterOpen = source[openIndex + markerLength]
    // 收尾：标记前最后一个字符 + 标记后一个字符
    const beforeClose = source[closeIndex - 1]
    const next = closeIndex + markerLength >= source.length ? ' ' : source[closeIndex + markerLength]

    if (!canOpen(prev, afterOpen) || !canClose(beforeClose, next)) continue

    if (openIndex > lastIndex) {
      nodes.push({ type: 'text', value: source.slice(lastIndex, openIndex) })
    }
    nodes.push({
      type: isStrong ? 'strong' : 'emphasis',
      children: [{ type: 'text', value: isStrong ? match[2] : match[3] }]
    })
    lastIndex = match.index + match[0].length
  }

  if (nodes.length === 0) return [node]

  if (lastIndex < source.length) {
    nodes.push({ type: 'text', value: source.slice(lastIndex) })
  }
  return nodes
}

/** 开启判定：标记后不能是空白；后跟标点时，前面必须是空白或标点 */
function canOpen(prev, next) {
  if (WHITESPACE_RE.test(next)) return false
  return !isPunctLike(next) || WHITESPACE_RE.test(prev) || isPunctLike(prev)
}

/** 收尾判定：标记前不能是空白；前接标点时，后面必须是空白或标点 */
function canClose(prev, next) {
  if (WHITESPACE_RE.test(prev)) return false
  return !isPunctLike(prev) || WHITESPACE_RE.test(next) || isPunctLike(next)
}
