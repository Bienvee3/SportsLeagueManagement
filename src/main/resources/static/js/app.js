/* Sports League Management — client interactions (Bootstrap 5) */

(function () {
  'use strict';

  /* ---- app language (EN/HR buttons) ---- */
  document.querySelectorAll('[data-app-lang]').forEach(btn => {
    btn.addEventListener('click', () => {
      if (btn.classList.contains('active')) return;
      const url = new URL(window.location.href);
      url.searchParams.set('appLang', btn.dataset.appLang);
      window.location.assign(url.toString());
    });
  });


  /* ---- AI chronicle (all roles read; only ADMIN/OFFICIAL get the Generate button) ---- */
  const chronicleCard = document.getElementById('chronicle-card');
  if (chronicleCard) {
    const out = document.getElementById('chronicle-text');
    const generateBtn = chronicleCard.querySelector('[data-chronicle-generate]'); // absent for VIEWER
    const canWrite = generateBtn !== null;
    const url = chronicleCard.dataset.url;
    const query = '?lang=' + chronicleCard.dataset.chronicleLang;
    const csrf = document.querySelector('meta[name="_csrf"]').content;
    const hintHtml = out.innerHTML;
    const setBusy = busy => chronicleCard.querySelectorAll('button').forEach(b => b.disabled = busy);

    const showText = text => { out.className = 'chronicle-text mb-0'; out.textContent = text; };
    const showHint = () => { out.className = 'chronicle-text mb-0 text-secondary small'; out.innerHTML = hintHtml; };
    const showWorking = () => { out.className = 'chronicle-text mb-0 text-secondary'; out.textContent = document.body.dataset.msgGenerating; };

    const otherLang = chronicleCard.dataset.chronicleLang === 'CROATIAN' ? 'ENGLISH' : 'CROATIAN';
    const note = document.getElementById('chronicle-note');
    let original = false;   // true when the shown text is the other-language original (no translation available)

    async function call(method, path, lang) {
      const q = lang ? '?lang=' + lang : query;
      const res = await fetch(url + path + q, {
        method, credentials: 'same-origin', headers: {'X-CSRF-TOKEN': csrf}
      });
      if (res.status === 204) return null;            // nothing stored / nothing to translate
      if (!res.ok) throw new Error('HTTP ' + res.status);
      return (await res.json()).text;
    }

    async function guarded(task) {
      setBusy(true);
      original = false;
      try {
        const text = await task();
        text === null ? showHint() : showText(text);
      } catch (e) {
        out.className = 'chronicle-text mb-0 text-danger';
        out.textContent = document.body.dataset.msgChronicleError + ' (' + e.message + ')';
      } finally {
        note.classList.toggle('d-none', !original);
        setBusy(false);
      }
    }

    // The stored chronicle of the other language, read-only (no provider call): shown, with a note, when the
    // translation is missing or failed, so the text never disappears just because the language changed.
    async function originalText() {
      const text = await call('GET', '', otherLang);
      original = text !== null;
      return text;
    }

    // Page load: the stored chronicle (read-only GET, no provider call). ADMIN/OFFICIAL additionally
    // translate a chronicle that only exists in the other language via the explicit translate action;
    // if that fails (quota, timeout) or the user cannot translate, the original is shown instead.
    guarded(async () => {
      const stored = await call('GET', '');
      if (stored !== null) return stored;
      if (!canWrite) return originalText();
      showWorking();
      try {
        return await call('POST', '/translate');
      } catch (e) {
        const text = await originalText();
        if (text === null) throw e;
        return text;
      }
    });

    if (canWrite) {
      generateBtn.addEventListener('click', () => guarded(() => { showWorking(); return call('POST', ''); }));
    }
  }
  /* ---- confirm dangerous actions ---- */
  document.querySelectorAll('[data-confirm]').forEach(btn => {
    btn.addEventListener('click', e => {
      if (!confirm(btn.dataset.confirm)) e.preventDefault();
    });
  });

  /* ---- auto-dismiss alerts ---- */
  document.querySelectorAll('.alert-dismissible.auto-dismiss').forEach(el => {
    setTimeout(() => {
      const bsAlert = bootstrap.Alert.getOrCreateInstance(el);
      bsAlert && bsAlert.close();
    }, 4000);
  });

  /* ---- keep the active tab after a form submit on the same page ----
     Every action redirects back to the page it came from (POST-redirect-GET), which used to reset the
     view to the first tab. The last tab is remembered per page and restored only when the previous page
     was this same page (a submit or a reload); arriving from elsewhere shows the default tab. A URL hash
     such as #actions or #lineups always wins. */
  const tabButtons = document.querySelectorAll('.nav-tabs [data-bs-toggle="tab"]');
  if (tabButtons.length) {
    const key = 'active-tab:' + location.pathname;
    tabButtons.forEach(btn => btn.addEventListener('shown.bs.tab', () => {
      sessionStorage.setItem(key, btn.dataset.bsTarget);
    }));
    let samePage = false;
    try { samePage = document.referrer && new URL(document.referrer).pathname === location.pathname; } catch (e) { /* no referrer */ }
    const fromHash = location.hash ? location.hash + '-pane' : null;
    const wanted = fromHash || (samePage ? sessionStorage.getItem(key) : null);
    const btn = wanted && Array.from(tabButtons).find(b => b.dataset.bsTarget === wanted);
    if (btn) bootstrap.Tab.getOrCreateInstance(btn).show();
  }

  /* ---- match sheet: lineup row checkboxes (starter unchecks bench and vice versa) ---- */
  document.querySelectorAll('tr[data-lineup-row]').forEach(row => {
    const starter = row.querySelector('input[name="starterIds"]');
    const bench   = row.querySelector('input[name="benchIds"]');
    if (starter && bench) {
      starter.addEventListener('change', () => { if (starter.checked) bench.checked = false; });
      bench.addEventListener('change',   () => { if (bench.checked) starter.checked = false; });
    }
  });

  /* ---- match event form: toggle between lineup select and free-text name by team ---- */
  const eventForm = document.querySelector('form[data-event-form]');
  if (eventForm) {
    const teamSelect = eventForm.querySelector('select[name="teamId"]');
    const textFields = eventForm.querySelectorAll('[data-text-field]');
    const lineupFields = eventForm.querySelectorAll('[data-lineup-field]');
    const playerSelects = eventForm.querySelectorAll('select[name="playerId"], select[name="relatedPlayerId"]');

    function syncEventFields() {
      const opt = teamSelect.selectedOptions[0];
      const hasLineup = opt && opt.dataset.hasLineup === 'true';
      const teamId = opt ? opt.value : '';

      textFields.forEach(wrapper => {
        wrapper.classList.toggle('d-none', hasLineup);
        wrapper.querySelectorAll('input, select').forEach(input => input.disabled = hasLineup);
      });
      lineupFields.forEach(wrapper => {
        wrapper.classList.toggle('d-none', !hasLineup);
        wrapper.querySelectorAll('input, select').forEach(input => input.disabled = !hasLineup);
      });
      playerSelects.forEach(sel => {
        Array.from(sel.options).forEach((option, idx) => {
          if (idx === 0) return; // keep "Select player…"
          const matches = option.dataset.team === teamId;
          option.hidden = !matches;
          option.disabled = !matches;
        });
        if (sel.selectedOptions[0] && sel.selectedOptions[0].disabled) {
          sel.value = '';
        }
      });
    }

    teamSelect && teamSelect.addEventListener('change', syncEventFields);
    syncEventFields();
  }

})();
