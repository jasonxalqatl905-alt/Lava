import { saveToCollection } from './firebase-config.js';

// AOS init if available
window.addEventListener('DOMContentLoaded', () => {
  if (window.AOS && typeof window.AOS.init === 'function') {
    window.AOS.init({ duration: 700, once: true, offset: 60 });
  }
});

// Non-AOS IntersectionObserver fallback for [data-reveal]
const io = 'IntersectionObserver' in window ? new IntersectionObserver((entries) => {
  for (const entry of entries) {
    if (entry.isIntersecting) {
      entry.target.classList.add('visible');
      io.unobserve(entry.target);
    }
  }
}, { rootMargin: '0px 0px -10% 0px', threshold: 0.1 }) : null;

document.querySelectorAll('[data-reveal]').forEach((el) => io?.observe(el));

// Mobile nav toggle
const navToggle = document.querySelector('.nav-toggle');
const navMenu = document.getElementById('nav-menu');
if (navToggle && navMenu) {
  navToggle.addEventListener('click', () => {
    const expanded = navToggle.getAttribute('aria-expanded') === 'true';
    navToggle.setAttribute('aria-expanded', (!expanded).toString());
    navMenu.classList.toggle('open');
  });
}

// Close mobile nav on link click
document.querySelectorAll('#nav-menu a').forEach((link) => {
  link.addEventListener('click', () => {
    if (navMenu?.classList.contains('open')) {
      navMenu.classList.remove('open');
      navToggle?.setAttribute('aria-expanded', 'false');
    }
  });
});

// Header scrolled state
const headerEl = document.querySelector('.site-header');
const setScrolled = () => {
  if (!headerEl) return;
  if (window.scrollY > 12) headerEl.classList.add('scrolled');
  else headerEl.classList.remove('scrolled');
};
window.addEventListener('scroll', setScrolled, { passive: true });
setScrolled();

// Simple slideshow
function initSlideshow(root) {
  const slides = Array.from(root.querySelectorAll('.slide'));
  const prevBtn = root.querySelector('.slide-btn.prev');
  const nextBtn = root.querySelector('.slide-btn.next');
  const indicators = Array.from(root.querySelectorAll('.indicator'));
  let index = 0;
  let timerId;

  const show = (i) => {
    index = (i + slides.length) % slides.length;
    slides.forEach((s, si) => s.classList.toggle('active', si === index));
    indicators.forEach((ind, ii) => {
      const active = ii === index;
      ind.classList.toggle('active', active);
      ind.setAttribute('aria-selected', active ? 'true' : 'false');
      ind.tabIndex = active ? 0 : -1;
    });
  };

  const next = () => show(index + 1);
  const prev = () => show(index - 1);

  prevBtn?.addEventListener('click', prev);
  nextBtn?.addEventListener('click', next);
  indicators.forEach((btn, i) => btn.addEventListener('click', () => show(i)));

  // autoplay
  const start = () => { timerId = window.setInterval(next, 5000); };
  const stop = () => { window.clearInterval(timerId); };
  root.addEventListener('mouseenter', stop);
  root.addEventListener('mouseleave', start);
  start();
}

document.querySelectorAll('[data-slideshow]').forEach(initSlideshow);

// Floating buttons
const toTopBtn = document.querySelector('.floating-btn.to-top');
const waBtn = document.querySelector('.floating-btn.whatsapp');
const toggleFloat = () => {
  const show = window.scrollY > 200;
  toTopBtn?.classList.toggle('show', show);
  waBtn?.classList.toggle('show', true);
};
window.addEventListener('scroll', toggleFloat, { passive: true });
window.addEventListener('load', toggleFloat);
toTopBtn?.addEventListener('click', () => window.scrollTo({ top: 0, behavior: 'smooth' }));

// Set year
const yearEl = document.getElementById('year');
if (yearEl) yearEl.textContent = new Date().getFullYear().toString();

// Helper to handle form submit with loading states
function bindForm(formId, collectionName, mapFields) {
  const form = document.getElementById(formId);
  if (!form) return;
  const statusEl = form.querySelector('.form-note, [role="status"]');
  const button = form.querySelector('button[type="submit"]');
  const btnText = button?.querySelector('.btn-text');
  const btnSpinner = button?.querySelector('.btn-spinner');

  async function onSubmit(e) {
    e.preventDefault();
    if (!form.checkValidity()) {
      form.reportValidity?.();
      return;
    }

    try {
      button?.classList.add('loading');
      btnSpinner?.classList.add('show');
      if (statusEl) statusEl.textContent = 'Sending...';

      const formData = new FormData(form);
      const payload = mapFields ? mapFields(formData) : Object.fromEntries(formData.entries());
      payload.createdAt = new Date().toISOString();

      await saveToCollection(collectionName, payload);

      if (statusEl) {
        statusEl.textContent = 'Thank you! We will get back to you shortly.';
        statusEl.style.color = 'green';
      }
      form.reset();
    } catch (err) {
      console.error(err);
      if (statusEl) {
        statusEl.textContent = 'Something went wrong. Please try again later.';
        statusEl.style.color = 'crimson';
      }
    } finally {
      button?.classList.remove('loading');
      btnSpinner?.classList.remove('show');
    }
  }

  form.addEventListener('submit', onSubmit);
}

bindForm('booking-form', 'bookings', (fd) => ({
  fullName: fd.get('fullName')?.toString().trim(),
  email: fd.get('email')?.toString().trim(),
  phone: fd.get('phone')?.toString().trim(),
  service: fd.get('service')?.toString(),
  date: fd.get('date')?.toString(),
  message: fd.get('message')?.toString().trim()
}));

bindForm('contact-form', 'contacts', (fd) => ({
  fullName: fd.get('fullName')?.toString().trim(),
  email: fd.get('email')?.toString().trim(),
  message: fd.get('message')?.toString().trim()
}));

bindForm('newsletter-form', 'newsletters', (fd) => ({
  email: fd.get('email')?.toString().trim()
}));
