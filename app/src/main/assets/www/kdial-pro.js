(function () {
  'use strict';
  if (window.__KDIAL_PRO_LOADED__) return;
  window.__KDIAL_PRO_LOADED__ = true;

  const LS_LANG = 'kdial_pro_lang';
  const LS_SHAPE = 'kdial_pro_avatar_shape';

  /* ---------------- 1. BILINGUAL ENGINE (AUTO / AR / EN) ---------------- */
  const EN_TO_AR = {
    'Phone': 'الهاتف',
    'Contacts': 'جهات الاتصال',
    'Stats': 'الإحصائيات',
    'Analytics': 'الإحصائيات',
    'Settings': 'الإعدادات',
    'All': 'الكل',
    'Missed': 'فائتة',
    'Recorded': 'مسجّلة',
    'Outgoing': 'صادرة',
    'Incoming': 'واردة',
    'All Time': 'كل الوقت',
    'Today': 'اليوم',
    '7 Days': '7 أيام',
    '30 Days': '30 يوم',
    'Call': 'اتصال',
    'WhatsApp': 'واتساب',
    'Telegram': 'تيليجرام',
    'SMS': 'رسالة',
    'Favorite': 'المفضلة',
    'Favorites': 'المفضلة',
    'Edit': 'تعديل',
    'Share': 'مشاركة',
    'Block': 'حظر',
    'Unblock': 'إلغاء الحظر',
    'Copy': 'نسخ',
    'Copied': 'تم النسخ',
    'Search': 'بحث',
    'Total': 'الإجمالي',
    'Talk Time': 'مدة المكالمات',
    'Not connected': 'لم يتم الرد',
    'CONTACT INSIGHTS': 'إحصائيات جهة الاتصال',
    'CALL LOGS': 'سجل المكالمات',
    'No recent calls with this contact.': 'لا توجد مكالمات حديثة مع جهة الاتصال هذه.',
    'Total Talk Time': 'إجمالي وقت المكالمات',
    'Total Calls': 'إجمالي المكالمات',
    'Answer Rate': 'نسبة الرد',
    'Recorded Calls': 'المكالمات المسجّلة',
    'CALL BREAKDOWN': 'توزيع المكالمات',
    'TOP 5 PEOPLE': 'أكثر 5 أشخاص',
    'PEAK ACTIVITY': 'ذروة النشاط',
    'Time': 'الوقت',
    'Calls': 'المكالمات',
    'Choose Photo': 'اختيار صورة',
    'Remove Photo': 'حذف الصورة',
    'Save': 'حفظ',
    'Cancel': 'إلغاء',
    'Delete': 'حذف',
    'Delete Contact': 'حذف جهة الاتصال',
    'Edit Contact': 'تعديل جهة الاتصال',
    'New Contact': 'جهة اتصال جديدة',
    'Add Contact': 'إضافة جهة اتصال',
    'Name': 'الاسم',
    'Mobile': 'جوال',
    'Language': 'اللغة',
    'Auto': 'تلقائي',
    'Avatar Shape': 'شكل الصور',
    'Squircle': 'مربع دائري',
    'Circle': 'دائرة',
    'Appearance': 'المظهر',
    'Dark Mode': 'الوضع الليلي',
    'Tap to paste': 'اضغط للصق',
    'Blocklist': 'قائمة الحظر',
    'Allowlist': 'القائمة البيضاء'
  };

  const AR_TO_EN = {};
  Object.keys(EN_TO_AR).forEach(function (k) {
    if (!AR_TO_EN[EN_TO_AR[k]]) AR_TO_EN[EN_TO_AR[k]] = k;
  });

  function getDeviceLang() {
    try {
      if (window.AndroidBridge && typeof window.AndroidBridge.getDeviceLanguage === 'function') {
        const dl = String(window.AndroidBridge.getDeviceLanguage() || '').toLowerCase();
        if (dl.startsWith('ar')) return 'ar';
        if (dl) return 'en';
      }
    } catch (_) {}
    const nav = String(navigator.language || 'en').toLowerCase();
    return nav.startsWith('ar') ? 'ar' : 'en';
  }

  function getSavedLangPref() {
    return localStorage.getItem(LS_LANG) || 'auto';
  }

  function getEffectiveLang() {
    const pref = getSavedLangPref();
    return pref === 'auto' ? getDeviceLang() : pref;
  }

  function isAr() {
    return getEffectiveLang() === 'ar';
  }

  function t(en, ar) {
    return isAr() ? ar : en;
  }

  function translateTextString(raw, toAr) {
    const trimmed = raw.trim();
    if (!trimmed) return null;
    const dict = toAr ? EN_TO_AR : AR_TO_EN;
    if (dict[trimmed]) return raw.replace(trimmed, dict[trimmed]);
    if (toAr) {
      let m = trimmed.match(/^(\d+)\s+contacts$/i);
      if (m) return raw.replace(trimmed, m[1] + ' جهة اتصال');
      m = trimmed.match(/^(\d+)\s+calls\s+analyzed$/i);
      if (m) return raw.replace(trimmed, 'تم تحليل ' + m[1] + ' مكالمة');
      m = trimmed.match(/^(\d+)\s+CALLS$/i);
      if (m) return raw.replace(trimmed, m[1] + ' مكالمة');
      m = trimmed.match(/^(\d+)\s+TOTAL$/i);
      if (m) return raw.replace(trimmed, 'الإجمالي ' + m[1]);
    } else {
      let m = trimmed.match(/^(\d+)\s+جهة اتصال$/);
      if (m) return raw.replace(trimmed, m[1] + ' contacts');
      m = trimmed.match(/^تم تحليل\s+(\d+)\s+مكالمة$/);
      if (m) return raw.replace(trimmed, m[1] + ' calls analyzed');
      m = trimmed.match(/^(\d+)\s+مكالمة$/);
      if (m) return raw.replace(trimmed, m[1] + ' CALLS');
      m = trimmed.match(/^الإجمالي\s+(\d+)$/);
      if (m) return raw.replace(trimmed, m[1] + ' TOTAL');
    }
    return null;
  }

  let translating = false;
  function applyLanguageToDOM(root) {
    if (translating) return;
    translating = true;
    try {
      const toAr = isAr();
      document.documentElement.lang = toAr ? 'ar' : 'en';
      document.documentElement.dir = toAr ? 'rtl' : 'ltr';
      document.body.classList.toggle('kdial-rtl', toAr);

      const scope = root || document.body;
      const walker = document.createTreeWalker(scope, NodeFilter.SHOW_TEXT, null);
      let node;
      while ((node = walker.nextNode())) {
        const parent = node.parentElement;
        if (!parent) continue;
        const tag = parent.tagName;
        if (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'NOSCRIPT') continue;
        if (parent.closest('.v-row, .row-wrap, [data-no-i18n="1"]')) continue;
        const rep = translateTextString(node.nodeValue, toAr);
        if (rep !== null && rep !== node.nodeValue) {
          node.nodeValue = rep;
        }
      }

      scope.querySelectorAll('input[placeholder], textarea[placeholder]').forEach(function (inp) {
        const ph = inp.getAttribute('placeholder') || '';
        const rep = translateTextString(ph, toAr);
        if (rep !== null && rep !== ph) inp.setAttribute('placeholder', rep);
      });
    } finally {
      translating = false;
    }
  }

  /* ---------------- 2. PRO STYLES (LIQUID GLASS + 48px AVATARS + RTL) ---------------- */
  function injectProStyles() {
    const old = document.getElementById('kdial-pro-styles');
    if (old) old.remove();
    const st = document.createElement('style');
    st.id = 'kdial-pro-styles';
    st.textContent = `
      * { -webkit-tap-highlight-color: transparent; }
      button, a, .chip, .dock button, .row-fg { touch-action: manipulation; }

      /* Clean glass header without heavy per-frame GPU blur choke */
      .glass-header-wrap {
        padding-top: 38px !important;
        backdrop-filter: none !important;
        -webkit-backdrop-filter: none !important;
        background: linear-gradient(180deg, rgba(247,250,255,0.96) 0%, rgba(238,244,255,0.90) 100%) !important;
        contain: layout paint style;
      }
      body.dark .glass-header-wrap, [data-theme="dark"] .glass-header-wrap {
        background: linear-gradient(180deg, rgba(16,20,28,0.96) 0%, rgba(16,20,28,0.90) 100%) !important;
      }
      .dock, .dock.glass-strong {
        backdrop-filter: none !important;
        -webkit-backdrop-filter: none !important;
        contain: layout paint style;
      }
      .v-viewport {
        overscroll-behavior-y: contain;
        -webkit-overflow-scrolling: touch;
        transform: translateZ(0);
      }
      .v-row, .row-wrap { contain: layout paint style; }

      /* Keep phone numbers & digits LTR even in Arabic RTL mode */
      .kdial-rtl .row-sub,
      .kdial-rtl .phone-num,
      .kdial-rtl [class*="phone"],
      .kdial-rtl [class*="number"],
      .kdial-rtl .dial-display,
      .kdial-rtl .keypad {
        direction: ltr;
        unicode-bidi: isolate;
      }

      /* Upgraded 48px Contact Avatars + crisp face-centered framing */
      .avatar, .c-avatar, .contact-avatar, .row-avatar {
        width: 48px !important;
        height: 48px !important;
        min-width: 48px !important;
        min-height: 48px !important;
        overflow: hidden !important;
        background-size: cover !important;
        background-position: center 20% !important;
        background-repeat: no-repeat !important;
        box-shadow: inset 0 0 0 1px rgba(0, 0, 0, 0.06);
        transition: border-radius 0.2s ease;
      }
      .avatar img, .c-avatar img, .contact-avatar img, .row-avatar img {
        width: 100% !important;
        height: 100% !important;
        object-fit: cover !important;
        object-position: center 20% !important;
        display: block !important;
      }
      body.kdial-shape-squircle .avatar,
      body.kdial-shape-squircle .c-avatar,
      body.kdial-shape-squircle .contact-avatar,
      body.kdial-shape-squircle .row-avatar {
        border-radius: 15px !important;
      }
      body.kdial-shape-circle .avatar,
      body.kdial-shape-circle .c-avatar,
      body.kdial-shape-circle .contact-avatar,
      body.kdial-shape-circle .row-avatar {
        border-radius: 50% !important;
      }

      /* Flagship iOS Liquid Glass Confirmation Modal */
      #kdial-glass-confirm-backdrop {
        position: fixed;
        inset: 0;
        z-index: 99999;
        display: flex;
        align-items: center;
        justify-content: center;
        padding: 24px;
        background: rgba(10, 14, 24, 0.42);
        opacity: 0;
        pointer-events: none;
        transition: opacity 0.22s ease;
      }
      #kdial-glass-confirm-backdrop.open {
        opacity: 1;
        pointer-events: auto;
      }
      #kdial-glass-confirm-card {
        width: 100%;
        max-width: 320px;
        border-radius: 28px;
        padding: 24px 20px 18px;
        text-align: center;
        background: linear-gradient(160deg, rgba(255,255,255,0.94), rgba(242,246,255,0.88));
        border: 1px solid rgba(255,255,255,0.75);
        box-shadow: 0 24px 60px rgba(0, 0, 0, 0.24), inset 0 1px 0 rgba(255,255,255,0.9);
        color: #111827;
        transform: scale(0.9) translateY(10px);
        transition: transform 0.26s cubic-bezier(0.32, 0.72, 0, 1);
      }
      body.dark #kdial-glass-confirm-card,
      [data-theme="dark"] #kdial-glass-confirm-card {
        background: linear-gradient(160deg, rgba(32,38,50,0.95), rgba(20,24,33,0.92));
        border: 1px solid rgba(255,255,255,0.14);
        box-shadow: 0 24px 64px rgba(0, 0, 0, 0.55), inset 0 1px 0 rgba(255,255,255,0.12);
        color: #F8FAFC;
      }
      #kdial-glass-confirm-backdrop.open #kdial-glass-confirm-card {
        transform: scale(1) translateY(0);
      }
      .kgc-icon {
        width: 52px;
        height: 52px;
        margin: 0 auto 14px;
        border-radius: 18px;
        display: flex;
        align-items: center;
        justify-content: center;
      }
      .kgc-icon.danger { background: rgba(255, 59, 48, 0.14); color: #FF3B30; }
      .kgc-icon.info { background: rgba(0, 122, 255, 0.14); color: #007AFF; }
      .kgc-title { font-size: 18px; font-weight: 800; margin: 0 0 6px; letter-spacing: -0.2px; }
      .kgc-desc { font-size: 13.5px; line-height: 1.5; opacity: 0.74; margin: 0 0 20px; }
      .kgc-actions { display: flex; gap: 10px; }
      .kgc-btn {
        flex: 1;
        height: 46px;
        border: none;
        border-radius: 16px;
        font-size: 15px;
        font-weight: 700;
        cursor: pointer;
        transition: transform 0.12s ease, opacity 0.12s ease;
      }
      .kgc-btn:active { transform: scale(0.96); }
      .kgc-cancel {
        background: rgba(120, 130, 150, 0.14);
        color: inherit;
      }
      .kgc-confirm-danger {
        background: linear-gradient(180deg, #FF453A, #FF2D20);
        color: #FFFFFF;
        box-shadow: 0 6px 18px rgba(255, 59, 48, 0.34);
      }
      .kgc-confirm-info {
        background: linear-gradient(180deg, #0A84FF, #007AFF);
        color: #FFFFFF;
        box-shadow: 0 6px 18px rgba(0, 122, 255, 0.32);
      }

      /* Remove Photo button */
      .kdial-remove-photo-btn {
        display: inline-flex;
        align-items: center;
        justify-content: center;
        gap: 6px;
        padding: 9px 14px;
        margin-inline-start: 8px;
        border-radius: 14px;
        border: 1px solid rgba(255, 59, 48, 0.28);
        background: rgba(255, 59, 48, 0.10);
        color: #FF3B30;
        font-size: 13px;
        font-weight: 700;
        cursor: pointer;
      }
      .kdial-remove-photo-btn:active { transform: scale(0.96); }

      /* Pro Settings Card (Language + Avatar Shape) */
      #kdial-pro-settings-card {
        margin: 12px 0 16px;
        padding: 14px;
        border-radius: 22px;
        background: rgba(255, 255, 255, 0.72);
        border: 1px solid rgba(15, 23, 42, 0.07);
        box-shadow: 0 6px 20px rgba(15, 23, 42, 0.04);
      }
      body.dark #kdial-pro-settings-card,
      [data-theme="dark"] #kdial-pro-settings-card {
        background: rgba(255, 255, 255, 0.06);
        border: 1px solid rgba(255, 255, 255, 0.09);
      }
      .kps-row { display: flex; flex-direction: column; gap: 8px; }
      .kps-row + .kps-row {
        margin-top: 14px;
        padding-top: 14px;
        border-top: 1px solid rgba(120, 130, 150, 0.14);
      }
      .kps-label { font-size: 13px; font-weight: 700; opacity: 0.78; }
      .kps-seg {
        display: flex;
        gap: 6px;
        padding: 4px;
        border-radius: 15px;
        background: rgba(120, 130, 150, 0.12);
      }
      .kps-seg button {
        flex: 1;
        height: 36px;
        border: none;
        border-radius: 12px;
        background: transparent;
        color: inherit;
        font-size: 13px;
        font-weight: 700;
        cursor: pointer;
        transition: background 0.18s ease, color 0.18s ease, box-shadow 0.18s ease;
      }
      .kps-seg button.active {
        background: #FFFFFF;
        color: #0F172A;
        box-shadow: 0 2px 8px rgba(0, 0, 0, 0.10);
      }
      body.dark .kps-seg button.active,
      [data-theme="dark"] .kps-seg button.active {
        background: rgba(255, 255, 255, 0.16);
        color: #FFFFFF;
      }
    `;
    document.head.appendChild(st);
  }

  /* ---------------- 3. FIX TOP CLIPPING UNDER FLOATING HEADER ---------------- */
  function syncHeaderClearance() {
    document.querySelectorAll('.view').forEach(function (v) {
      const h = v.querySelector('.glass-header-wrap');
      if (!h) return;
      const hh = h.offsetHeight;
      if (!hh || hh < 40) return;
      const clearance = hh + 10;

      // For virtual lists: shift .v-spacer down so row 0 starts cleanly below the header
      v.querySelectorAll('.v-spacer').forEach(function (sp) {
        sp.style.marginTop = clearance + 'px';
      });
      // For Analytics / standard scroll views
      v.querySelectorAll('.stats-scroll, .stats-body, .scroll-area, .scroll-body').forEach(function (el) {
        if (!el.querySelector('.v-spacer')) {
          el.style.paddingTop = (clearance + 4) + 'px';
        }
      });
    });
  }

  /* ---------------- 4. LIQUID GLASS CONFIRMATION MODAL ---------------- */
  let modalEl = null;
  let activeConfirmResolve = null;

  function ensureGlassConfirmModal() {
    if (modalEl) return modalEl;
    const wrap = document.createElement('div');
    wrap.id = 'kdial-glass-confirm-backdrop';
    wrap.setAttribute('data-no-i18n', '1');
    wrap.innerHTML = `
      <div id="kdial-glass-confirm-card" role="dialog" aria-modal="true">
        <div class="kgc-icon danger" id="kgc-icon"></div>
        <h3 class="kgc-title" id="kgc-title"></h3>
        <p class="kgc-desc" id="kgc-desc"></p>
        <div class="kgc-actions">
          <button type="button" class="kgc-btn kgc-cancel" id="kgc-cancel"></button>
          <button type="button" class="kgc-btn kgc-confirm-danger" id="kgc-ok"></button>
        </div>
      </div>
    `;
    document.body.appendChild(wrap);
    wrap.addEventListener('click', function (e) {
      if (e.target === wrap) closeGlassConfirm(false);
    });
    wrap.querySelector('#kgc-cancel').addEventListener('click', function () { closeGlassConfirm(false); });
    wrap.querySelector('#kgc-ok').addEventListener('click', function () { closeGlassConfirm(true); });
    modalEl = wrap;
    return wrap;
  }

  function closeGlassConfirm(result) {
    if (!modalEl) return;
    modalEl.classList.remove('open');
    const fn = activeConfirmResolve;
    activeConfirmResolve = null;
    if (fn) fn(result);
  }

  function openGlassConfirm(opts) {
    const m = ensureGlassConfirmModal();
    const isDanger = opts.tone !== 'info';
    const iconBox = m.querySelector('#kgc-icon');
    iconBox.className = 'kgc-icon ' + (isDanger ? 'danger' : 'info');
    iconBox.innerHTML = isDanger
      ? '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>'
      : '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><path d="M12 8v4"/><path d="M12 16h.01"/></svg>';
    m.querySelector('#kgc-title').textContent = opts.title;
    m.querySelector('#kgc-desc').textContent = opts.desc;
    m.querySelector('#kgc-cancel').textContent = opts.cancelText || t('Cancel', 'إلغاء');
    const okBtn = m.querySelector('#kgc-ok');
    okBtn.textContent = opts.okText || t('Confirm', 'تأكيد');
    okBtn.className = 'kgc-btn ' + (isDanger ? 'kgc-confirm-danger' : 'kgc-confirm-info');

    requestAnimationFrame(function () { m.classList.add('open'); });
    return new Promise(function (resolve) {
      activeConfirmResolve = resolve;
    });
  }

  function bindConfirmGuards() {
    window.confirm = function () { return true; };

    document.addEventListener('click', function (e) {
      const btn = e.target && e.target.closest ? e.target.closest('button, [role="button"]') : null;
      if (!btn || btn.closest('#kdial-glass-confirm-backdrop')) return;
      if (btn.dataset.kdialBypass === '1') {
        btn.dataset.kdialBypass = '';
        return;
      }

      const txt = (btn.innerText || btn.textContent || '').trim().toLowerCase();
      const idCls = ((btn.id || '') + ' ' + (btn.className || '')).toLowerCase();

      const isUnblock = txt.includes('unblock') || txt.includes('إلغاء الحظر');
      const isBlock = !isUnblock && (
        txt === 'block' || txt === 'حظر' ||
        idCls.includes('cd-block') || idCls.includes('btn-block')
      );
      const isDelete = (
        txt === 'delete' || txt === 'delete contact' ||
        txt === 'حذف' || txt === 'حذف جهة الاتصال' ||
        idCls.includes('delete-contact') || idCls.includes('btn-delete')
      );

      if (!isBlock && !isUnblock && !isDelete) return;

      e.preventDefault();
      e.stopImmediatePropagation();

      const cfg = isDelete
        ? {
            tone: 'danger',
            title: t('Delete Contact?', 'حذف جهة الاتصال؟'),
            desc: t('This contact will be removed from Kdial.', 'سيتم حذف جهة الاتصال هذه من التطبيق.'),
            okText: t('Delete', 'حذف')
          }
        : isUnblock
        ? {
            tone: 'info',
            title: t('Unblock Number?', 'إلغاء حظر الرقم؟'),
            desc: t('Calls from this number will ring normally again.', 'ستصلك المكالمات من هذا الرقم بشكل طبيعي مرة أخرى.'),
            okText: t('Unblock', 'إلغاء الحظر')
          }
        : {
            tone: 'danger',
            title: t('Block Number?', 'حظر هذا الرقم؟'),
            desc: t('Incoming calls from this number will be blocked automatically.', 'سيتم حظر المكالمات الواردة من هذا الرقم تلقائيًا.'),
            okText: t('Block', 'حظر')
          };

      openGlassConfirm(cfg).then(function (ok) {
        if (ok) {
          btn.dataset.kdialBypass = '1';
          btn.click();
        }
      });
    }, true);
  }

  /* ---------------- 5. SMART PORTRAIT CROP + REMOVE PHOTO + INSTANT REFRESH ---------------- */
  let pendingPhotoDataUrl = null;
  let pendingPhotoRemoved = false;

  function makeOptimizedImages(file, cb) {
    const reader = new FileReader();
    reader.onload = function (ev) {
      const img = new Image();
      img.onload = function () {
        try {
          // High-res Hero Poster (max 900px)
          const maxSide = 900;
          const scale = Math.min(1, maxSide / Math.max(img.width, img.height));
          const pw = Math.round(img.width * scale);
          const ph = Math.round(img.height * scale);
          const c1 = document.createElement('canvas');
          c1.width = pw; c1.height = ph;
          c1.getContext('2d').drawImage(img, 0, 0, pw, ph);
          const posterUrl = c1.toDataURL('image/jpeg', 0.86);

          // Crisp 128x128 face-centered thumbnail (top-20% bias)
          const side = Math.min(img.width, img.height);
          const sx = Math.round((img.width - side) / 2);
          const sy = Math.round((img.height - side) * 0.2);
          const c2 = document.createElement('canvas');
          c2.width = 128; c2.height = 128;
          c2.getContext('2d').drawImage(img, sx, sy, side, side, 0, 0, 128, 128);
          const thumbUrl = c2.toDataURL('image/jpeg', 0.88);

          cb(posterUrl, thumbUrl);
        } catch (_) {
          cb(ev.target.result, ev.target.result);
        }
      };
      img.src = ev.target.result;
    };
    reader.readAsDataURL(file);
  }

  function getActiveContactPhone() {
    const detail = document.querySelector('#contact-detail, .contact-detail, [id*="detail"].open, [id*="detail"].active, [id*="detail"].show');
    if (!detail) return '';
    const txt = detail.innerText || '';
    const m = txt.match(/\+?\d[\d\s-]{6,}/);
    return m ? m[0].replace(/\D/g, '').slice(-9) : '';
  }

  function applyHeroPhotoImmediately(photoUrl) {
    const heroes = document.querySelectorAll('.cd-hero, .detail-hero, .poster-hero, [id*="detail-hero"], [id*="cd-hero"]');
    heroes.forEach(function (hero) {
      const img = hero.querySelector('img');
      const initEl = hero.querySelector('.cd-initials, .poster-initials, .hero-initials');
      if (photoUrl) {
        hero.style.backgroundImage = 'url("' + photoUrl + '")';
        hero.style.backgroundSize = 'cover';
        hero.style.backgroundPosition = 'center 20%';
        if (img) { img.src = photoUrl; img.style.display = 'block'; }
        if (initEl) initEl.style.display = 'none';
      } else {
        hero.style.backgroundImage = '';
        if (img) { img.removeAttribute('src'); img.style.display = 'none'; }
        if (initEl) initEl.style.display = '';
      }
    });
  }

  function clearStoredPhotoForCurrentContact() {
    const tail = getActiveContactPhone();
    try {
      if (window.GP && window.GP.state && Array.isArray(window.GP.state.contacts)) {
        window.GP.state.contacts.forEach(function (c) {
          const p = String(c.phone || c.number || '').replace(/\D/g, '').slice(-9);
          if (tail && p === tail) {
            c.photo = '';
            c.poster = '';
            c.avatar = '';
          }
        });
      }
      for (let i = 0; i < localStorage.length; i++) {
        const k = localStorage.key(i);
        if (!k) continue;
        if (k.toLowerCase().includes('photo') || k.toLowerCase().includes('poster') || k.toLowerCase().includes('custom')) {
          try {
            const raw = localStorage.getItem(k);
            if (!raw || raw[0] !== '{') continue;
            const obj = JSON.parse(raw);
            let changed = false;
            Object.keys(obj).forEach(function (ok) {
              if (tail && ok.replace(/\D/g, '').endsWith(tail)) {
                delete obj[ok];
                changed = true;
              }
            });
            if (changed) localStorage.setItem(k, JSON.stringify(obj));
          } catch (_) {}
        }
      }
    } catch (_) {}
  }

  function injectRemovePhotoButton() {
    document.querySelectorAll('input[type="file"]').forEach(function (inp) {
      const container = inp.parentElement;
      if (!container || container.querySelector('.kdial-remove-photo-btn')) return;
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'kdial-remove-photo-btn';
      btn.innerHTML = '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/></svg><span>' + t('Remove Photo', 'حذف الصورة') + '</span>';
      btn.addEventListener('click', function (e) {
        e.preventDefault();
        e.stopPropagation();
        inp.value = '';
        pendingPhotoDataUrl = null;
        pendingPhotoRemoved = true;
        clearStoredPhotoForCurrentContact();
        applyHeroPhotoImmediately('');
        const modal = inp.closest('.modal, .sheet, [id*="modal"], [id*="edit"]');
        if (modal) {
          modal.querySelectorAll('img').forEach(function (im) {
            im.removeAttribute('src');
            im.style.display = 'none';
          });
        }
        if (window.GP && typeof window.GP.renderContacts === 'function') {
          try { window.GP.renderContacts(); } catch (_) {}
        }
      });
      container.appendChild(btn);
    });
  }

  function bindPhotoFlow() {
    document.addEventListener('change', function (e) {
      const inp = e.target;
      if (!inp || inp.type !== 'file' || !inp.files || !inp.files[0]) return;
      pendingPhotoRemoved = false;
      makeOptimizedImages(inp.files[0], function (posterUrl) {
        pendingPhotoDataUrl = posterUrl;
        applyHeroPhotoImmediately(posterUrl);
      });
    }, true);

    document.addEventListener('click', function (e) {
      const btn = e.target && e.target.closest ? e.target.closest('button') : null;
      if (!btn) return;
      const txt = (btn.innerText || '').trim().toLowerCase();
      if (txt === 'save' || txt === 'حفظ' || txt.includes('save contact') || txt.includes('حفظ جهة')) {
        const photoToApply = pendingPhotoRemoved ? '' : pendingPhotoDataUrl;
        const wasRemoved = pendingPhotoRemoved;
        const hadChange = pendingPhotoRemoved || !!pendingPhotoDataUrl;
        pendingPhotoDataUrl = null;
        pendingPhotoRemoved = false;
        if (!hadChange) return;
        setTimeout(function () {
          if (wasRemoved) clearStoredPhotoForCurrentContact();
          applyHeroPhotoImmediately(photoToApply);
          if (window.GP && typeof window.GP.renderContacts === 'function') {
            try { window.GP.renderContacts(); } catch (_) {}
          }
        }, 120);
      }
    }, true);
  }

  /* ---------------- 6. SETTINGS CONTROLS (LANGUAGE + AVATAR SHAPE) ---------------- */
  function applyAvatarShape(shape) {
    const s = shape === 'circle' ? 'circle' : 'squircle';
    localStorage.setItem(LS_SHAPE, s);
    document.body.classList.remove('kdial-shape-squircle', 'kdial-shape-circle');
    document.body.classList.add('kdial-shape-' + s);
  }

  function injectProSettingsControls() {
    const settingsRoot = document.querySelector('#settings-body, .settings-body, #modal-settings .modal-body, #settings-sheet .sheet-body, [id*="settings"] .scroll-area, [id*="settings"] .modal-content');
    if (!settingsRoot || settingsRoot.querySelector('#kdial-pro-settings-card')) return;

    const card = document.createElement('div');
    card.id = 'kdial-pro-settings-card';
    card.setAttribute('data-no-i18n', '1');

    function renderCard() {
      const curLang = getSavedLangPref();
      const curShape = localStorage.getItem(LS_SHAPE) || 'squircle';
      card.innerHTML = `
        <div class="kps-row">
          <div class="kps-label">${t('Language', 'اللغة')}</div>
          <div class="kps-seg" data-group="lang">
            <button type="button" data-val="auto" class="${curLang === 'auto' ? 'active' : ''}">${t('Auto', 'تلقائي')}</button>
            <button type="button" data-val="ar" class="${curLang === 'ar' ? 'active' : ''}">العربية</button>
            <button type="button" data-val="en" class="${curLang === 'en' ? 'active' : ''}">English</button>
          </div>
        </div>
        <div class="kps-row">
          <div class="kps-label">${t('Avatar Shape', 'شكل الصور')}</div>
          <div class="kps-seg" data-group="shape">
            <button type="button" data-val="squircle" class="${curShape === 'squircle' ? 'active' : ''}">${t('Squircle', 'مربع دائري')}</button>
            <button type="button" data-val="circle" class="${curShape === 'circle' ? 'active' : ''}">${t('Circle', 'دائرة')}</button>
          </div>
        </div>
      `;
      card.querySelectorAll('.kps-seg button').forEach(function (b) {
        b.addEventListener('click', function () {
          const grp = b.parentElement.getAttribute('data-group');
          const val = b.getAttribute('data-val');
          if (grp === 'lang') {
            localStorage.setItem(LS_LANG, val);
            applyLanguageToDOM(document.body);
            renderCard();
          } else if (grp === 'shape') {
            applyAvatarShape(val);
            renderCard();
          }
        });
      });
    }

    renderCard();
    settingsRoot.insertBefore(card, settingsRoot.firstChild);
  }

  /* ---------------- 7. NATIVE SHARE + STATUS BAR THEME SYNC ---------------- */
  function setupNativeIntegrations() {
    if (window.AndroidBridge && typeof window.AndroidBridge.shareText === 'function') {
      navigator.share = function (data) {
        return new Promise(function (resolve) {
          const title = (data && data.title) ? String(data.title) : t('Share Contact', 'مشاركة جهة اتصال');
          const text = [data && data.text, data && data.url].filter(Boolean).join('\n') || title;
          window.AndroidBridge.shareText(title, text);
          resolve();
        });
      };
    }

    function syncStatusBarTheme() {
      const isDark = document.body.classList.contains('dark') ||
        document.documentElement.getAttribute('data-theme') === 'dark';
      if (window.AndroidBridge && typeof window.AndroidBridge.setLightStatusBars === 'function') {
        try { window.AndroidBridge.setLightStatusBars(!isDark); } catch (_) {}
      }
    }
    syncStatusBarTheme();
    new MutationObserver(syncStatusBarTheme).observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme', 'class'] });
    new MutationObserver(syncStatusBarTheme).observe(document.body, { attributes: true, attributeFilter: ['class', 'data-theme'] });
  }

  /* ---------------- 8. BOOTSTRAP ---------------- */
  function clearStuckToasts() {
    document.querySelectorAll('.toast, #toast').forEach(function (el) {
      el.classList.remove('show');
      el.textContent = '';
    });
  }

  clearStuckToasts();
  injectProStyles();
  applyAvatarShape(localStorage.getItem(LS_SHAPE) || 'squircle');
  setupNativeIntegrations();
  bindConfirmGuards();
  bindPhotoFlow();
  applyLanguageToDOM(document.body);
  injectRemovePhotoButton();
  injectProSettingsControls();
  syncHeaderClearance();

  setTimeout(syncHeaderClearance, 120);
  setTimeout(syncHeaderClearance, 450);
  window.addEventListener('resize', syncHeaderClearance);

  // Lightweight debounced observer for dynamically opened modals/tabs
  let obsTimer = 0;
  new MutationObserver(function () {
    clearTimeout(obsTimer);
    obsTimer = setTimeout(function () {
      injectRemovePhotoButton();
      injectProSettingsControls();
      syncHeaderClearance();
      applyLanguageToDOM(document.body);
    }, 80);
  }).observe(document.body, { childList: true, subtree: true, attributes: true, attributeFilter: ['class'] });

  window.KdialPro = {
    closeConfirm: function () {
      if (modalEl && modalEl.classList.contains('open')) {
        closeGlassConfirm(false);
        return true;
      }
      return false;
    }
  };
})();
