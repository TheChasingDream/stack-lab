<template>
  <div class="footer-container">
    <div class="footer-row">
      <!-- Logo和基本信息 -->
      <div class="footer-section logo-section">
        <div class="footer-logo">
          <el-icon class="logo-icon" :size="48"><Trophy /></el-icon>
          <h5 class="logo-text">{{ SITE.name }}</h5>
        </div>
        <div v-if="SITE.userAgreement || SITE.privacyPolicy" class="footer-links">
          <a
            v-if="SITE.userAgreement"
            :href="SITE.userAgreement"
            target="_blank"
            rel="noreferrer"
            class="footer-protocol-button"
          >《用户协议》</a>
          <a
            v-if="SITE.privacyPolicy"
            :href="SITE.privacyPolicy"
            target="_blank"
            rel="noreferrer"
            class="footer-protocol-button"
          >《隐私政策》</a>
        </div>
      </div>

      <!-- 友情链接（未配置则整块不渲染） -->
      <div v-if="SITE.links.length" class="footer-section">
        <h5 class="footer-title">友情链接</h5>
        <div class="footer-links">
          <a
            v-for="link in SITE.links"
            :key="link.url"
            :href="link.url"
            target="_blank"
            rel="noreferrer"
            class="footer-protocol-button"
          >{{ link.name }}</a>
        </div>
      </div>

      <!-- 联系我们（未配置邮箱则整块不渲染） -->
      <div v-if="SITE.contactEmail" class="footer-section">
        <h5 class="footer-title">联系我们</h5>
        <div class="footer-links">
          <a :href="`mailto:${SITE.contactEmail}`" class="footer-protocol-button">商务合作</a>
        </div>
      </div>
    </div>

    <!-- 版权信息 -->
    <footer class="copyright-footer">
      <span class="copyright-text">
        © {{ currentYear }} {{ SITE.name }}<template v-if="SITE.owner"> · {{ SITE.owner }}</template>
      </span>
      <a
        v-if="SITE.icp"
        class="footer-protocol-link"
        href="https://beian.miit.gov.cn/"
        target="_blank"
        rel="noreferrer"
      >{{ SITE.icp }}</a>
    </footer>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { Trophy } from '@element-plus/icons-vue'
import { SITE } from '../constants/site'

// 获取当前年份
const currentYear = computed(() => {
  return new Date().getFullYear()
})
</script>

<style scoped>
.footer-container {
  background: linear-gradient(135deg, var(--primary-brown) 0%, var(--secondary-brown) 100%);
  padding: 60px 0 0;
  border-top: 4px solid var(--accent-gold);
  position: relative;
}

.footer-container::before {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 2px;
  background: linear-gradient(90deg, var(--accent-gold) 0%, var(--accent-copper) 50%, var(--accent-gold) 100%);
}

.footer-row {
  max-width: 1200px;
  margin: 0 auto;
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(250px, 1fr));
  gap: 40px;
  padding: 0 26px 40px;
}

.footer-section {
  display: flex;
  flex-direction: column;
}

.logo-section {
  padding-left: 0;
}

.footer-logo {
  display: flex;
  align-items: center;
  margin-bottom: 20px;
}

.logo-icon {
  margin-right: 12px;
  margin-top: -10px;
}

.logo-text {
  font-size: 18px;
  font-weight: 600;
  color: var(--bg-card);
  margin: 0;
  text-shadow: 1px 1px 3px rgba(0, 0, 0, 0.3);
}

.footer-title {
  font-size: 18px;
  font-weight: 600;
  color: var(--bg-card);
  margin: 0 0 20px 0;
  letter-spacing: 1px;
  text-shadow: 1px 1px 3px rgba(0, 0, 0, 0.3);
}

.footer-links {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding-left: 46px;
}

.logo-section .footer-links {
  padding-left: 46px;
}

.footer-section:not(.logo-section) .footer-links {
  padding-left: 0;
}

.footer-protocol-button {
  color: var(--bg-card);
  text-decoration: none;
  font-size: 14px;
  line-height: 1.5;
  transition: all 0.3s ease;
  display: inline-block;
  padding: 6px 0;
  position: relative;
}

.footer-protocol-button::before {
  content: '';
  position: absolute;
  bottom: 2px;
  left: 0;
  width: 0;
  height: 1px;
  background: var(--accent-gold);
  transition: width 0.3s ease;
}

.footer-protocol-button:hover {
  color: #FFFFFF;
  transform: translateX(4px);
}

.footer-protocol-button:hover::before {
  width: 100%;
}

.copyright-footer {
  text-align: center;
  margin-bottom: 40px;
  color: var(--bg-card);
  font-size: 14px;
  padding: 30px 20px 0;
  border-top: 1px solid rgba(210, 180, 140, 0.2);
  position: relative;
}

.copyright-footer::before {
  content: '';
  position: absolute;
  top: 0;
  left: 50%;
  transform: translateX(-50%);
  width: 100px;
  height: 1px;
  background: var(--accent-gold);
}

.copyright-text {
  margin-right: 20px;
  font-weight: 500;
}

.footer-protocol-link {
  color: var(--bg-card);
  text-decoration: none;
  margin: 0 12px;
  transition: all 0.3s ease;
  position: relative;
  padding: 2px 0;
}

.footer-protocol-link::before {
  content: '';
  position: absolute;
  bottom: 0;
  left: 0;
  width: 0;
  height: 1px;
  background: var(--accent-gold);
  transition: width 0.3s ease;
}

.footer-protocol-link:hover {
  color: #FFFFFF;
}

.footer-protocol-link:hover::before {
  width: 100%;
}

/* 响应式设计 */
@media (max-width: 768px) {
  .footer-row {
    grid-template-columns: 1fr;
    gap: 30px;
    padding: 0 20px 30px;
  }

  .footer-links {
    padding-left: 0 !important;
  }

  .logo-section .footer-links {
    padding-left: 0 !important;
  }

  .copyright-footer {
    font-size: 12px;
    line-height: 1.5;
  }

  .copyright-text {
    display: block;
    margin: 0 0 10px 0;
  }
}

@media (max-width: 480px) {
  .footer-container {
    padding: 30px 0 0;
  }

  .footer-row {
    padding: 0 15px 20px;
  }

  .footer-logo {
    justify-content: center;
  }

  .footer-section {
    text-align: center;
  }

  .footer-links {
    align-items: center;
  }
}
</style>
