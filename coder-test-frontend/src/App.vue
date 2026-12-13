<template>
  <div id="app">
    <div class="app-content">
      <router-view />
    </div>
    <GlobalFooter />
  </div>
</template>

<script setup>
import GlobalFooter from './components/GlobalFooter.vue'
</script>

<style>

:root {
  /* 古朴配色方案 */
  --primary-sand: #D2B48C;           /* 沙黄色主色 */
  --primary-brown: #806C52;          /* 棕褐色主色（较原 #8B7355 加深一档：浅色文字压此底 4.89:1） */
  --secondary-sand: #F5DEB3;         /* 浅沙色 */
  --secondary-brown: #A0522D;        /* 深棕色 */
  --accent-gold: #DAA520;            /* 金色强调：仅用于边框/装饰/徽章，勿作浅底正文文字（仅 2.1:1） */
  --accent-gold-text: #7A5C00;       /* 浅底上的金色文字/图标（卡片底 6.10:1，金银牌浅底 5.41:1） */
  --accent-gold-on-dark: #FFD98A;    /* 深棕底上的金色图标（3.71:1，满足图形 3:1） */
  --accent-copper: #B87333;          /* 铜色强调 */
  
  /* 中性色 */
  --text-primary: #3C2415;           /* 深棕色文字 */
  --text-secondary: #6B5B47;         /* 中棕色文字 */
  --text-muted: #7A6A55;             /* 浅棕色文字（卡片底 5.09:1；原 #8B7D6B 仅 3.91:1） */
  --bg-primary: #FAF7F0;             /* 主背景色 */
  --bg-secondary: #F5F1E8;           /* 次背景色 */
  --bg-card: #FEFCF7;                /* 卡片背景 */
  
  /* 边框和阴影 */
  --border-light: #D2BC98;           /* 浅色边框（装饰分隔，1.8:1；原 #E8DCC6 仅 1.32:1 几乎不可见） */
  --border-medium: #D2B48C;          /* 中色边框 */
  --shadow-light: rgba(139, 115, 85, 0.1);
  --shadow-medium: rgba(139, 115, 85, 0.2);
  --shadow-heavy: rgba(139, 115, 85, 0.3);

  /* 薪资涨跌语义色：全站统一"涨=红、跌=绿"，数值本身带 +/- 号，不单靠颜色表意 */
  --salary-up: #C0392B;              /* 涨（卡片底 5.30:1） */
  --salary-down: #16793F;            /* 跌（卡片底 5.33:1） */
  --salary-flat: #6B5B47;            /* 持平（6.38:1） */

  /* 作答正确性语义色：与涨跌色同值但语义独立（答对/答错是通用约定，
     不随股市红绿习惯变化）；漏选用深金，表示"该选但没选" */
  --answer-correct: #16793F;         /* 选对（卡片底 5.33:1） */
  --answer-wrong: #C0392B;           /* 误选（卡片底 5.30:1） */
  --answer-missed: #7A5C00;          /* 漏选（卡片底 6.10:1） */

  /* 字体分工：衬线只给标题与短标语（承担古风气质），其余 UI 与长文一律无衬线。
     原因：Windows 上衬线兜底会落到 SimSun，小字号发虚、拉丁字形等宽，
     放进正文/表格/输入框/选项等密集区域代价最大；大字号标题则没有这个问题。
     注意包名：Windows 常见安装的是 "Noto Serif SC"（NotoSerifSC-VF.ttf），
     而 "Noto Serif CJK SC" 是另一个包，写错会匹配不上而落到 SimSun；
     Times New Roman 放在 SimSun 之前，用于在没有 Noto Serif SC 的机器上兜底拉丁字形。 */
  --font-serif: 'Source Han Serif SC', 'Source Han Serif CN', 'Noto Serif SC',
    'Noto Serif CJK SC', 'Songti SC', 'Times New Roman', 'SimSun', '宋体', serif;
  --font-ui: system-ui, -apple-system, 'Segoe UI', 'Microsoft YaHei', 'PingFang SC', sans-serif;
}

* {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}

body {
  font-family: var(--font-ui);
  background: linear-gradient(135deg, var(--bg-primary) 0%, var(--bg-secondary) 100%);
  color: var(--text-primary);
  line-height: 1.6;
}

/* 代码一律等宽：body 改成无衬线后，未显式声明的 code 会跟着变，
   这里兜底保证 AI 讲解、报告等处的行内代码仍是等宽字体 */
code,
kbd,
samp,
pre {
  font-family: 'SFMono-Regular', Consolas, 'Liberation Mono', Menlo, monospace;
}

#app {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: 
    radial-gradient(circle at 20% 80%, rgba(210, 180, 140, 0.1) 0%, transparent 50%),
    radial-gradient(circle at 80% 20%, rgba(139, 115, 85, 0.1) 0%, transparent 50%);
}

.app-content {
  flex: 1;
}

/* 全局按钮样式 */
.el-button {
  border-radius: 6px !important;
  font-family: inherit !important;
  font-weight: 500 !important;
  letter-spacing: 0.5px !important;
  transition: all 0.3s ease !important;
}

.el-button--primary {
  background: linear-gradient(135deg, var(--primary-brown) 0%, var(--secondary-brown) 100%) !important;
  border: 2px solid var(--primary-brown) !important;
  box-shadow: 0 4px 12px var(--shadow-medium) !important;
}

.el-button--primary:hover {
  background: linear-gradient(135deg, var(--secondary-brown) 0%, var(--primary-brown) 100%) !important;
  transform: translateY(-2px) !important;
  box-shadow: 0 6px 20px var(--shadow-heavy) !important;
}

.el-button--default {
  background: var(--bg-card) !important;
  border: 2px solid var(--border-medium) !important;
  color: var(--text-primary) !important;
}

.el-button--default:hover {
  background: var(--secondary-sand) !important;
  border-color: var(--primary-brown) !important;
  transform: translateY(-1px) !important;
}

/* 全局卡片样式 */
.el-card {
  border: 2px solid var(--border-light) !important;
  border-radius: 12px !important;
  background: var(--bg-card) !important;
  box-shadow: 0 8px 24px var(--shadow-light) !important;
  transition: all 0.3s ease !important;
}

/* 不再给所有 el-card 加 hover 上浮：大容器卡片（后台表格、答题卡、结果卡）
   在鼠标划过时整体位移会干扰点击。需要 hover 反馈的卡片请在各自组件里写，
   例如 Home 的 .feature-card。 */

/* 全局标签样式：Element Plus 默认的蓝/绿/橙/红与沙黄棕褐体系冲突，像样式没做完。
   语义按"描边 → 金描边+深金字 → 实心深棕"分级，不只靠色相区分（色弱友好） */
.el-tag {
  background-color: var(--bg-secondary) !important;
  border-color: var(--border-medium) !important;
  color: var(--text-secondary) !important;
  font-family: var(--font-ui) !important;
}

.el-tag--primary {
  border-color: var(--primary-brown) !important;
  color: var(--secondary-brown) !important;
}

.el-tag--success {
  border-color: var(--accent-copper) !important;
  color: var(--text-secondary) !important;
}

.el-tag--warning {
  border-color: var(--accent-gold) !important;
  color: var(--accent-gold-text) !important;
}

.el-tag--danger {
  background-color: var(--secondary-brown) !important;
  border-color: var(--secondary-brown) !important;
  color: var(--bg-card) !important;
}

/* 全局标题样式 */
h1, h2, h3, h4, h5, h6 {
  color: var(--text-primary);
  font-weight: 600;
  letter-spacing: 1px;
}

/* 标题与短标语用衬线；其余（正文、表格、输入框、选项、按钮、长文）继承 body 的无衬线。
   非 h 标签但承担标题/标语职责的元素也列在这里，避免以后新增时漏掉。 */
h1, h2, h3, h4, h5, h6,
.hero-subtitle,
.section-subtitle,
.section-title {
  font-family: var(--font-serif);
}
</style>
