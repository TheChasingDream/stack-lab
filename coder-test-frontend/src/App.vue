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

  /* 字体：标题与正文用衬线撑古风；UI 文本（选项、标签、表格、按钮）用系统无衬线。
     Windows 上全局兜底会落到 SimSun，其拉丁字形等宽，密集 UI 区观感差 */
  --font-ui: system-ui, -apple-system, 'Segoe UI', 'Microsoft YaHei', 'PingFang SC', sans-serif;
}

* {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}

body {
  font-family: 'Source Han Serif SC', 'Noto Serif CJK SC', 'SimSun', '宋体', 'Times New Roman', serif;
  background: linear-gradient(135deg, var(--bg-primary) 0%, var(--bg-secondary) 100%);
  color: var(--text-primary);
  line-height: 1.6;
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
</style>
