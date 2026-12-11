/* Motion 12.43.0 (MIT), Framer Motion's vanilla engine, vendored in vendor/motion.js. */
(() => {
  const M = window.Motion;
  const root = document.documentElement;
  const reduce = matchMedia('(prefers-reduced-motion: reduce)').matches;

  if (!M || reduce) { root.classList.remove('js'); return; }

  const ease = [0.16, 1, 0.3, 1];

  // The hero is painted immediately; Motion moves it, it never hides it.
  M.animate('.hero__text > *', {
    transform: ['translateY(16px)', 'translateY(0)'],
  }, { duration: 0.7, delay: M.stagger(0.08), ease });

  M.animate('.hero__screens .shot', {
    transform: ['translateY(24px) scale(0.985)', 'translateY(0) scale(1)'],
  }, { duration: 0.8, delay: M.stagger(0.1, { startDelay: 0.16 }), ease });

  const seen = new WeakSet();
  document.querySelectorAll('[data-reveal]').forEach((el) => {
    M.inView(el, () => {
      if (seen.has(el)) return;
      seen.add(el);
      M.animate(el, {
        opacity: [0.55, 1],
        transform: ['translateY(18px)', 'translateY(0)'],
      }, { duration: 0.7, ease });
    }, { margin: '0px 0px -12% 0px', amount: 0.2 });
  });

  const panels = [...document.querySelectorAll('[data-feature-panel]')];
  const shots = [...document.querySelectorAll('[data-feature-shot]')];
  if (panels.length && shots.length) {
    const show = (id) => shots.forEach((s) => s.toggleAttribute('data-active', s.dataset.featureShot === id));
    const io = new IntersectionObserver((entries) => {
      for (const e of entries) if (e.isIntersecting) show(e.target.dataset.featurePanel);
    }, { rootMargin: '-42% 0px -42% 0px' });
    panels.forEach((p) => io.observe(p));
  }
})();
