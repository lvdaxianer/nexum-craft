<template>
  <div class="auth-layout">
    <aside class="auth-brand" aria-label="平台介绍">
      <div class="auth-brand__logo">
        <span class="auth-brand__mark" aria-hidden="true">N</span>
        <div>
          <strong>Nexum Craft</strong>
          <span>PRIVATE WORKBENCH</span>
        </div>
      </div>

      <div class="auth-brand__hero">
        <p class="auth-brand__eyebrow">PRIVATE AI CODING PLATFORM</p>
        <h1>把想法变成<br />可以运行的代码</h1>
        <p>公司级私有化 AI Coding 工作台：从项目、工作区到 Agent 任务，全链路在内网闭环。</p>
        <div class="auth-brand__features">
          <div class="auth-feature">
            <span class="auth-feature__icon" aria-hidden="true">⌂</span>
            <div>
              <strong>私有化部署</strong>
              <span>代码与数据不出内网，路径级物理隔离</span>
            </div>
          </div>
          <div class="auth-feature">
            <span class="auth-feature__icon" aria-hidden="true">⚙</span>
            <div>
              <strong>Agent 工作台</strong>
              <span>任务排队、快照恢复、长任务状态可追踪</span>
            </div>
          </div>
          <div class="auth-feature">
            <span class="auth-feature__icon" aria-hidden="true">⛨</span>
            <div>
              <strong>组织与权限治理</strong>
              <span>部门、角色、审计一体化管控</span>
            </div>
          </div>
        </div>
      </div>

      <div class="auth-brand__footer">
        <span>NEXUM CRAFT V0.1</span>
        <span>INTERNAL USE ONLY</span>
      </div>
    </aside>

    <main class="auth-main">
      <RouterView />
    </main>
  </div>
</template>

<style lang="scss" scoped>
.auth-layout {
  display: flex;
  min-height: 100vh;
}

.auth-brand {
  position: relative;
  display: flex;
  width: 46%;
  flex-direction: column;
  justify-content: space-between;
  gap: 2rem;
  padding: clamp(1.5rem, 3.5vw, 3.5rem) clamp(1.5rem, 3.5vw, 3.5rem) clamp(1.2rem, 2.5vw, 2.5rem);
  overflow: hidden;
  background:
    radial-gradient(50rem 30rem at -10% -20%, rgba(34, 197, 94, 0.35), transparent 60%),
    radial-gradient(40rem 26rem at 110% 110%, rgba(34, 197, 94, 0.22), transparent 60%),
    linear-gradient(160deg, #0b3d24 0%, #0f5132 55%, #0b3d24 100%);
  color: #eafff2;
}

.auth-brand::before {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(234, 255, 242, 0.05) 1px, transparent 1px),
    linear-gradient(90deg, rgba(234, 255, 242, 0.05) 1px, transparent 1px);
  background-size: 3rem 3rem;
  content: '';
  pointer-events: none;
}

.auth-brand__logo {
  position: relative;
  display: flex;
  align-items: center;
  gap: 0.8rem;
}

.auth-brand__mark {
  display: grid;
  width: 2.9rem;
  height: 2.9rem;
  flex: 0 0 auto;
  place-items: center;
  border-radius: 0.6rem;
  background: linear-gradient(160deg, var(--color-accent-strong), var(--color-accent));
  box-shadow: 0 0.6rem 1.6rem rgba(0, 0, 0, 0.3);
  color: #fff;
  font-size: 1.3rem;
  font-weight: 900;
}

.auth-brand__logo strong {
  font-size: 1.1rem;
  letter-spacing: 0.02em;
}

.auth-brand__logo span {
  display: block;
  margin-top: 0.2rem;
  color: rgba(234, 255, 242, 0.6);
  font-size: 0.6rem;
  letter-spacing: 0.18em;
}

.auth-brand__hero {
  position: relative;
  max-width: 30rem;
}

.auth-brand__eyebrow {
  margin: 0 0 1.1rem;
  color: #7ef0ac;
  font-size: 0.68rem;
  font-weight: 800;
  letter-spacing: 0.22em;
}

.auth-brand__hero h1 {
  margin: 0;
  font-size: clamp(1.9rem, 3.2vw, 2.7rem);
  letter-spacing: -0.04em;
  line-height: 1.18;
}

.auth-brand__hero > p {
  margin: 1.1rem 0 0;
  color: rgba(234, 255, 242, 0.75);
  font-size: 0.92rem;
  line-height: 1.7;
}

.auth-brand__features {
  display: grid;
  gap: 1rem;
  margin-top: 2.4rem;
}

.auth-feature {
  display: flex;
  align-items: flex-start;
  gap: 0.9rem;
}

.auth-feature__icon {
  display: grid;
  width: 2.3rem;
  height: 2.3rem;
  flex: 0 0 auto;
  place-items: center;
  border: 1px solid rgba(234, 255, 242, 0.25);
  border-radius: 0.55rem;
  background: rgba(234, 255, 242, 0.08);
  color: #7ef0ac;
  font-size: 0.85rem;
}

.auth-feature strong {
  display: block;
  font-size: 0.88rem;
}

.auth-feature span:not(.auth-feature__icon) {
  display: block;
  margin-top: 0.25rem;
  color: rgba(234, 255, 242, 0.65);
  font-size: 0.74rem;
  line-height: 1.6;
}

.auth-brand__footer {
  position: relative;
  display: flex;
  justify-content: space-between;
  color: rgba(234, 255, 242, 0.45);
  font-size: 0.66rem;
  letter-spacing: 0.08em;
}

.auth-main {
  display: grid;
  flex: 1;
  min-width: 0;
  place-items: center;
  padding: clamp(1.5rem, 4vw, 3rem);
  background: var(--color-canvas);
}

@media (max-width: 56rem) {
  .auth-layout {
    flex-direction: column;
  }

  .auth-brand {
    width: 100%;
    padding: 1.5rem 1.5rem 1.8rem;
  }

  .auth-brand__features,
  .auth-brand__footer,
  .auth-brand__hero > p {
    display: none;
  }

  .auth-brand__hero h1 {
    font-size: 1.5rem;
  }

  .auth-brand__eyebrow {
    margin-bottom: 0.6rem;
  }

  .auth-main {
    padding: 2rem 1.25rem 3rem;
  }
}
</style>
