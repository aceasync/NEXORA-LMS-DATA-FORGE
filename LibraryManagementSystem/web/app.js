(function () {
  'use strict';

  /* ================= Helpers ================= */
  const pad = n => String(n).padStart(2, '0');
  const parse = s => new Date(s + 'T00:00:00');
  const fmt = s => s ? parse(s).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }) : '—';
  const diffDays = (a, b) => Math.round((parse(a) - parse(b)) / 86400000);
  const esc = s => String(s == null ? '' : s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const $ = (sel, root) => (root || document).querySelector(sel);
  const peso = n => 'P' + Number(n).toFixed(2);
  const plural = (n, w) => n + ' ' + w + (n === 1 ? '' : 's');

  /* ================= Talking to the Java server (/api/...) ================= */
  async function request(method, path, params, quiet401) {
    let url = '/api/' + path;
    const opts = { method: method, credentials: 'same-origin', headers: {} };
    const clean = {};
    Object.keys(params || {}).forEach(k => { if (params[k] !== undefined && params[k] !== null && params[k] !== '') clean[k] = params[k]; });
    const qs = new URLSearchParams(clean).toString();
    if (method === 'GET') { if (qs) url += '?' + qs; }
    else { opts.headers['Content-Type'] = 'application/x-www-form-urlencoded'; opts.body = qs; }

    let res, data = null;
    try { res = await fetch(url, opts); }
    catch (e) { throw new Error('Cannot reach the server. Is the Java program still running?'); }
    try { data = await res.json(); } catch (e) { /* no body */ }
    if (res.status === 401 && !quiet401 && path !== 'login') { location.replace('auth.html'); throw new Error('Please sign in.'); }
    if (!res.ok) throw new Error((data && data.error) || 'Something went wrong.');
    return data;
  }
  const get = (path, params) => request('GET', path, params);
  const post = (path, params) => request('POST', path, params);

  /* ================= UI helpers ================= */
  function toast(msg) {
    const t = document.createElement('div');
    t.className = 'toast';
    t.textContent = msg;
    document.body.appendChild(t);
    setTimeout(() => t.remove(), 3200);
  }

  const STATUS = { out: ['Borrowed', 'blue'], overdue: ['Overdue', 'red'], returned: ['Returned', 'grey'] };
  const statusLabel = r => STATUS[r.status][0];
  const statusPill = r => '<span class="pill ' + STATUS[r.status][1] + '">' + STATUS[r.status][0] + '</span>';

  /* Generic form modal. fields: [{name,label,type,value,options:[{value,label}],required,readonly,placeholder,min}]
     onSubmit(data) may be async; throw an Error (or return a string) to show a message in the form. */
  function openModal(opts) {
    const wrap = document.createElement('div');
    wrap.className = 'modal-backdrop';
    const fieldHtml = opts.fields.map(f => {
		if (f.checkbox) {
		  return '<div class="field"><label class="check"><input type="checkbox" name="' + f.name + '" data-controls="' + esc(f.controls || '') + '"><span>' + esc(f.label) + '</span></label>' +
		    (f.hint ? '<small class="hint">' + esc(f.hint) + '</small>' : '') + '</div>';
		}
      const common = 'name="' + f.name + '"' + (f.required ? ' required' : '') + (f.readonly ? ' readonly' : '');
      const control = f.options
        ? '<select ' + common + '>' + f.options.map(o => '<option value="' + esc(o.value) + '"' + (o.value === f.value ? ' selected' : '') + '>' + esc(o.label) + '</option>').join('') + '</select>'
        : '<input ' + common + ' type="' + (f.type || 'text') + '" value="' + esc(f.value || '') + '" placeholder="' + esc(f.placeholder || '') + '"' + (f.min ? ' min="' + f.min + '"' : '') + '>';
      return '<div class="field"><label>' + esc(f.label) + control + '</label></div>';
    }).join('');
    wrap.innerHTML = '<form class="modal card"><h2>' + esc(opts.title) + '</h2>' + fieldHtml +
      '<p class="form-error" hidden></p><div class="modal-actions"><button type="button" class="btn btn-ghost" data-close>Cancel</button>' +
      '<button class="btn btn-primary">' + esc(opts.submitLabel || 'Save') + '</button></div></form>';
    document.body.appendChild(wrap);
    const form = $('form', wrap), errBox = $('.form-error', wrap);
    const close = () => wrap.remove();
    wrap.addEventListener('mousedown', e => { if (e.target === wrap) close(); });
    $('[data-close]', wrap).addEventListener('click', close);
    form.addEventListener('submit', async e => {
      e.preventDefault();
      const data = Object.fromEntries(new FormData(form).entries());
      Object.keys(data).forEach(k => { if (typeof data[k] === 'string') data[k] = data[k].trim(); });
      try {
        const err = await opts.onSubmit(data);
        if (err) { errBox.textContent = err; errBox.hidden = false; } else close();
      } catch (ex) { errBox.textContent = ex.message; errBox.hidden = false; }
    });
	// a checkbox can switch another field off (used for "This book has no ISBN")
	form.querySelectorAll('input[type=checkbox][data-controls]').forEach(cb => cb.addEventListener('change', () => {
	  const target = form.querySelector('[name="' + cb.dataset.controls + '"]');
	  if (!target) return;
	  target.disabled = cb.checked;
	  if (cb.checked) { target.dataset.old = target.placeholder; target.value = ''; target.placeholder = 'A library code will be made for you'; target.required = false; }
	  else { target.placeholder = target.dataset.old || ''; target.required = true; target.focus(); }
	}));
	const first = form.querySelector('input:not([readonly]):not([type=checkbox]), select');
	if (first) first.focus();
  }

  /* Read-only pop-up (used for a borrower's history). */
  function openInfo(title, html) {
    const wrap = document.createElement('div');
    wrap.className = 'modal-backdrop';
    wrap.innerHTML = '<div class="modal wide card"><h2>' + esc(title) + '</h2><div class="modal-scroll">' + html +
      '</div><div class="modal-actions"><button class="btn btn-primary" data-close>Close</button></div></div>';
    document.body.appendChild(wrap);
    const close = () => wrap.remove();
    wrap.addEventListener('mousedown', e => { if (e.target === wrap) close(); });
    $('[data-close]', wrap).addEventListener('click', close);
  }

  /* ================= App shell (sidebar) ================= */
  const ICONS = {
    dashboard: '<rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/>',
    books: '<path d="M4 5a2 2 0 0 1 2-2h13v16H6a2 2 0 0 0-2 2V5z"/><path d="M8 7h7"/>',
    borrowers: '<circle cx="9" cy="8" r="3.5"/><path d="M2.5 20c0-3.6 2.9-6 6.5-6s6.5 2.4 6.5 6"/><path d="M16 4.5a3.5 3.5 0 0 1 0 7M18 14.5c2 .7 3.5 2.4 3.5 5.5"/>',
    counter: '<path d="M4 8h14l-3-3M20 16H6l3 3"/>',
    history: '<path d="M3 12a9 9 0 1 0 3-6.7L3 8"/><path d="M3 3v5h5M12 7v5l3 2"/>',
    logout: '<path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4M16 17l5-5-5-5M21 12H9"/>'
  };
  const icon = n => '<svg viewBox="0 0 24 24">' + ICONS[n] + '</svg>';
  const NAV = [
    ['dashboard', 'Dashboard', 'dashboard.html'],
    ['books', 'Books', 'books.html'],
    ['borrowers', 'Borrowers', 'borrowers.html'],
    ['counter', 'Counter', 'counter.html'],
    ['history', 'History', 'history.html']
  ];

  function hoursInfo() {
    const now = new Date(), mins = now.getHours() * 60 + now.getMinutes();
    if (mins >= 480 && mins < 1200) {
      const left = 1200 - mins;
      return { status: 'Open today', text: '8:00 AM — 8:00 PM', note: 'Closes in ' + Math.floor(left / 60) + 'h ' + pad(left % 60) + 'm', shut: false };
    }
    return { status: 'Closed now', text: '8:00 AM — 8:00 PM', note: 'Opens at 8:00 AM', shut: true };
  }

  function buildShell(page, me) {
    const initials = me.name.split(/\s+/).map(w => w[0]).slice(0, 2).join('').toUpperCase();
    const h = hoursInfo();
    const links = NAV.map(n => '<a href="' + n[2] + '" class="' + (n[0] === page ? 'active' : '') + '">' + icon(n[0]) + n[1] + '</a>').join('');
    document.body.insertAdjacentHTML('afterbegin',
      '<aside class="sidebar" id="sidebar">' +
      '<a class="brand" href="index.html"><span class="brand-mark"><img src="images/logo.png" alt="Nexora logo"></span><span>NEX<b>ORA</b></span></a>' +
      '<div class="user-card"><div class="avatar">' + esc(initials) + '</div><div><b>' + esc(me.name) + '</b><small>' + esc(me.role) + ' · Active</small></div></div>' +
      '<p class="nav-label">WORKSPACE</p><nav class="nav">' + links + '</nav>' +
      '<div class="side-foot"><small>LIBRARY HOURS</small><strong>' + h.status + '</strong><div class="hours">' + h.text + '</div>' +
      '<div class="closes' + (h.shut ? ' shut' : '') + '">' + h.note + '</div>' +
      '<button class="signout" id="signout">' + icon('logout') + 'Sign out</button></div></aside>');
    $('#signout').addEventListener('click', async () => {
      try { await post('logout'); } catch (e) { /* ignore */ }
      location.href = 'index.html';
    });
    const menu = $('#menuBtn'), side = $('#sidebar');
    if (menu) menu.addEventListener('click', () => side.classList.toggle('open'));
    const d = $('#libDate');
    if (d) d.textContent = 'Library date: ' + fmt(me.today);
  }

  /* ================= Pages ================= */
  const pages = {};

  /* ---------- Landing ---------- */
  pages.landing = async function (me) {
    if (me) { $('#navLogin').textContent = 'Open dashboard'; $('#navLogin').href = 'dashboard.html'; }
    $('#heroSearch').addEventListener('submit', e => {
      e.preventDefault();
      const q = $('#heroQuery').value.trim();
      location.href = 'books.html' + (q ? '?q=' + encodeURIComponent(q) : '');
    });
    const h = hoursInfo();
    $('#heroHours').textContent = h.shut ? 'Closed now · opens 8:00 AM' : 'Open today until 8:00 PM';
    try {
      const info = await get('public');
      $('#heroCount').textContent = info.copies.toLocaleString() + ' copies · ' + info.titles + ' titles';
      $('#readyNote').textContent = info.availableTitles + ' titles available now';
    } catch (e) {
      $('#heroCount').textContent = 'Server offline';
    }
  };

  /* ---------- Sign in (librarian only) ---------- */
  pages.auth = function () {
    $('#loginForm').addEventListener('submit', async e => {
      e.preventDefault();
      const f = e.target, err = $('#loginError');
      err.hidden = true;
      if (!f.email.value.trim() || !f.password.value) { err.textContent = 'Please enter your email and password.'; err.hidden = false; return; }
      try {
        await post('login', { email: f.email.value.trim(), password: f.password.value });
        location.href = 'dashboard.html';
      } catch (ex) { err.textContent = ex.message; err.hidden = false; }
    });
  };

  /* ---------- Dashboard ---------- */
  pages.dashboard = async function (me) {
    const [stats, hist, overdue, top] = await Promise.all([get('stats'), get('history'), get('overdue'), get('top')]);
    const today = stats.today;
    const hr = new Date().getHours();
    $('#todayLabel').textContent = parse(today).toLocaleDateString('en-US', { weekday: 'long', month: 'long', day: 'numeric' }).toUpperCase();
    $('#greeting').textContent = (hr < 12 ? 'Good morning' : hr < 18 ? 'Good afternoon' : 'Good evening') + ', ' + me.name + '.';

    const active = hist.filter(r => r.status !== 'returned');
    const dueWeek = active.filter(r => r.status === 'out' && diffDays(r.dueDate, today) <= 7).length;
    $('#welcomeSub').textContent = stats.overdue
      ? plural(stats.overdue, 'book') + (stats.overdue > 1 ? ' are' : ' is') + ' overdue and ' + dueWeek + ' due this week.'
      : plural(dueWeek, 'book') + (dueWeek === 1 ? ' is' : ' are') + ' due this week. Everything else is on track.';

    const stat = (cls, ico, label, val, sub) => '<div class="card stat"><div class="ico ' + cls + '">' + ico + '</div><div><small>' + label + '</small><strong>' + val + '</strong><span>' + sub + '</span></div></div>';
    $('#stats').innerHTML =
      stat('blue', '📚', 'Titles', stats.titles, 'In the catalog') +
      stat('green', '✅', 'Copies available', stats.available, 'Out of ' + stats.copies + ' copies') +
      stat('amber', '📖', 'Currently borrowed', stats.activeLoans, dueWeek + ' due this week') +
      stat('red', '⏰', 'Overdue', stats.overdue, stats.overdue ? 'Needs follow-up' : 'All clear');

    const recent = hist.slice(0, 6);       // the server sends newest first
    $('#recentBody').innerHTML = recent.length ? recent.map(r =>
      '<tr><td><strong>' + esc(r.title) + '</strong><small>' + esc(r.borrowerName) + '</small></td><td>' + fmt(r.borrowDate) + '</td><td>' + statusPill(r) + '</td></tr>').join('')
      : '<tr><td colspan="3" class="empty">No activity yet.</td></tr>';

    const due = active.slice().sort((a, b) => a.dueDate.localeCompare(b.dueDate)).slice(0, 5);
    $('#dueList').innerHTML = due.length ? due.map(r => {
      const d = diffDays(r.dueDate, today);
      const label = d < 0 ? '<span class="pill red">' + (-d) + 'd overdue</span>' : d === 0 ? '<span class="pill amber">Due today</span>' : '<span class="pill green">in ' + d + 'd</span>';
      return '<div class="due-item"><div><strong>' + esc(r.title) + '</strong><small>' + esc(r.borrowerName) + ' · ' + fmt(r.dueDate) + '</small></div>' + label + '</div>';
    }).join('') : '<p class="empty">No books are out right now.</p>';

    $('#overdueList').innerHTML = overdue.length ? overdue.map((r, i) =>
      '<div class="rank-item"><span class="rank-no">' + (i + 1) + '</span><div><strong>' + esc(r.title) + '</strong><small>' + esc(r.borrowerName) + ' · due ' + fmt(r.dueDate) + '</small></div>' +
      '<span class="pill red">' + r.daysOverdue + 'd · ' + peso(r.fine) + '</span></div>').join('')
      : '<p class="empty">No overdue loans. Skip ahead in time to see the ranking.</p>';

    $('#topList').innerHTML = top.length ? top.map((b, i) =>
      '<div class="rank-item"><span class="rank-no">' + (i + 1) + '</span><div><strong>' + esc(b.title) + '</strong><small>' + esc(b.author) + '</small></div>' +
      '<span class="pill blue">' + b.timesBorrowed + '× borrowed</span></div>').join('')
      : '<p class="empty">Nothing has been borrowed yet.</p>';

    const kv = (k, v) => '<dt>' + k + '</dt><dd>' + esc(v) + '</dd>';
    $('#hood').innerHTML =
      kv('Storage', stats.database + ' (data/nexora.db)') +
      kv('Hash table buckets (ISBN index)', stats.hashBuckets) +
      kv('Longest hash chain', stats.hashLongestChain) +
      kv('Title tree height (BST)', stats.treeHeight) +
      kv('Undo stack depth', stats.undoDepth) +
      kv('Default loan period', stats.loanDays + ' days') +
      kv('Borrowing limit', stats.maxLoans + ' books') +
      kv('Fine per overdue day', peso(stats.finePerDay));
    $('#dateNote').textContent = 'Library date: ' + fmt(today) + (stats.dayOffset ? ' (' + stats.dayOffset + ' days ahead of the real date)' : ' (today)');

    const rd = $('#resetDate');
    if (rd) {
      rd.disabled = !stats.dayOffset;
      rd.addEventListener('click', async () => {
        try { const r = await post('resetdate', {}); toast(r.message); setTimeout(() => location.reload(), 600); }
        catch (e) { toast(e.message); }
      });
    }

    document.querySelectorAll('[data-advance]').forEach(b => b.addEventListener('click', async () => {
      try { const r = await post('advance', { days: b.dataset.advance }); toast(r.message); setTimeout(() => location.reload(), 600); }
      catch (e) { toast(e.message); }
    }));
  };

  /* ---------- Books ---------- */
  pages.books = async function () {
    const q0 = new URLSearchParams(location.search).get('q');
    if (q0) $('#bookSearch').value = q0;
    let current = [], ticket = 0, timer = null;

    async function fillCategories() {
      const cur = $('#bookCat').value;
      const cats = await get('categories');
      $('#bookCat').innerHTML = '<option value="">All categories</option>' + cats.map(c => '<option>' + esc(c) + '</option>').join('');
      $('#bookCat').value = cats.includes(cur) ? cur : '';
    }

    async function render() {
      const my = ++ticket;
      let data;
      try { data = await get('books', { q: $('#bookSearch').value.trim(), category: $('#bookCat').value, sort: $('#bookSort').value }); }
      catch (e) { toast(e.message); return; }
      if (my !== ticket) return;           // a newer search is already running
      current = data.books;
      $('#bookCount').innerHTML = plural(data.count, 'book') + ' · found with <span class="method">' + esc(data.method) + '</span>';
      $('#bookBody').innerHTML = data.books.length ? data.books.map(b => {
        const pill = b.available === 0 ? '<span class="pill red">All out</span>' : '<span class="pill green">' + b.available + ' of ' + b.total + ' in</span>';
        const wait = b.waiting ? ' <span class="pill amber">' + b.waiting + ' waiting</span>' : '';
        return '<tr><td><strong>' + esc(b.title) + '</strong><small>' + esc(b.author) + ' · borrowed ' + b.timesBorrowed + '×</small></td><td class="mono">' + esc(b.isbn) + '</td><td>' + esc(b.category) + '</td><td>' + pill + wait + '</td>' +
          '<td class="actions"><button class="btn btn-ghost btn-sm" data-edit="' + esc(b.isbn) + '">Edit</button><button class="btn btn-danger btn-sm" data-del="' + esc(b.isbn) + '">Delete</button></td></tr>';
      }).join('') : '<tr><td colspan="5" class="empty">No books match your search.</td></tr>';
    }

    function bookFields(b) {
      b = b || {};
      return [
        { name: 'title', label: 'Title', value: b.title, required: true },
        { name: 'author', label: 'Author', value: b.author, required: true },
		{ name: 'isbn', label: b.isbn ? 'ISBN or library code' : 'ISBN (10 or 13 digits)', value: b.isbn, required: true, readonly: !!b.isbn },
		...(b.isbn ? [] : [{ name: 'noIsbn', checkbox: true, controls: 'isbn', label: 'This book has no ISBN', hint: 'The system gives it a library code such as NX-00001. Write that code on the book.' }]),
        { name: 'category', label: 'Category', value: b.category, required: true, placeholder: 'e.g. Science' },
        { name: 'copies', label: 'Total copies', type: 'number', min: 1, value: String(b.total || 1), required: true }
      ];
    }

    $('#addBook').addEventListener('click', () => openModal({
      title: 'Add book', fields: bookFields(), submitLabel: 'Add book',
      onSubmit: async d => {
		let isbn = '';
		if (!d.noIsbn) {
		  isbn = (d.isbn || '').replace(/[\s-]/g, '');
		  if (!/^\d{10}(\d{3})?$/.test(isbn)) return 'ISBN must be 10 or 13 digits. If the book has none, tick "This book has no ISBN".';
		}
		const added = await post('books/add', { isbn: isbn, title: d.title, author: d.author, category: d.category, copies: d.copies });
		await fillCategories(); await render(); toast(d.noIsbn ? 'Book added with library code ' + added.isbn : 'Book added');
        return null;
      }
    }));

    $('#bookBody').addEventListener('click', async e => {
      const ed = e.target.closest('[data-edit]'), del = e.target.closest('[data-del]');
      if (ed) {
        const book = current.find(b => b.isbn === ed.dataset.edit);
        openModal({
          title: 'Edit book', fields: bookFields(book), submitLabel: 'Save changes',
          onSubmit: async d => {
            await post('books/edit', { isbn: book.isbn, title: d.title, author: d.author, category: d.category, copies: d.copies });
            await fillCategories(); await render(); toast('Book updated');
            return null;
          }
        });
      }
      if (del) {
        const book = current.find(b => b.isbn === del.dataset.del);
        if (!confirm('Delete “' + book.title + '”?')) return;
        try { await post('books/delete', { isbn: book.isbn }); await fillCategories(); await render(); toast('Book deleted'); }
        catch (ex) { toast(ex.message); }
      }
    });

    $('#bookSearch').addEventListener('input', () => { clearTimeout(timer); timer = setTimeout(render, 200); });
    $('#bookCat').addEventListener('change', render);
    $('#bookSort').addEventListener('change', render);
    await fillCategories();
    await render();
  };

  /* ---------- Borrowers ---------- */
  pages.borrowers = async function () {
    let all = [];
    async function load() { all = await get('borrowers'); render(); }

    function render() {
      const q = $('#personSearch').value.trim().toLowerCase(), type = $('#personType').value;
      const list = all.filter(p => (!type || p.type === type) && (!q || (p.name + ' ' + p.email + ' ' + p.id).toLowerCase().includes(q)));
      $('#personCount').textContent = plural(list.length, 'borrower');
      $('#personBody').innerHTML = list.length ? list.map(p => {
        const n = p.activeLoans;
        const loans = (n ? '<span class="pill amber">' + n + ' of ' + p.maxLoans + ' on loan</span>' : '<span class="pill grey">None</span>') + (p.hasOverdue ? ' <span class="pill red">Overdue</span>' : '');
        return '<tr><td><strong>' + esc(p.name) + '</strong><small>' + esc(p.id) + (p.email ? ' · ' + esc(p.email) : '') + '</small></td><td><span class="pill blue">' + esc(p.type) + '</span></td>' +
          '<td>' + loans + '</td>' +
          '<td class="actions"><button class="btn btn-ghost btn-sm" data-hist="' + p.id + '">History</button><button class="btn btn-ghost btn-sm" data-edit="' + p.id + '">Edit</button><button class="btn btn-danger btn-sm" data-del="' + p.id + '">Delete</button></td></tr>';
      }).join('') : '<tr><td colspan="4" class="empty">No borrowers found.</td></tr>';
    }

    const fields = p => {
      p = p || {};
      return [
        { name: 'name', label: 'Full name', value: p.name, required: true },
        { name: 'email', label: 'Email', type: 'email', value: p.email },
        { name: 'type', label: 'Type', value: p.type || 'Student', options: ['Student', 'Professor', 'Guest'].map(v => ({ value: v, label: v })) }
      ];
    };

    $('#addPerson').addEventListener('click', () => openModal({
      title: 'Add borrower', fields: fields(), submitLabel: 'Add borrower',
      onSubmit: async d => {
        const r = await post('borrowers/add', { name: d.name, email: d.email, type: d.type });
        await load(); toast(r.message);
        return null;
      }
    }));

    $('#personBody').addEventListener('click', async e => {
      const hi = e.target.closest('[data-hist]'), ed = e.target.closest('[data-edit]'), del = e.target.closest('[data-del]');
      if (hi) {
        const person = all.find(p => p.id === hi.dataset.hist);
        try {
          const rows = await get('history', { borrowerId: person.id });
          const body = rows.length ? rows.map(r => '<tr><td><strong>' + esc(r.title) + '</strong></td><td>' + fmt(r.borrowDate) + '</td><td>' + fmt(r.dueDate) + '</td><td>' + fmt(r.returnDate) + '</td><td>' + (r.fine > 0 ? peso(r.fine) : '—') + '</td><td>' + statusPill(r) + '</td></tr>').join('')
            : '<tr><td colspan="6" class="empty">This borrower has not borrowed anything yet.</td></tr>';
          openInfo('History of ' + person.name, '<table><thead><tr><th>Book</th><th>Borrowed</th><th>Due</th><th>Returned</th><th>Fine</th><th>Status</th></tr></thead><tbody>' + body + '</tbody></table>');
        } catch (ex) { toast(ex.message); }
      }
      if (ed) {
        const person = all.find(p => p.id === ed.dataset.edit);
        openModal({
          title: 'Edit borrower', fields: fields(person), submitLabel: 'Save changes',
          onSubmit: async d => {
            await post('borrowers/edit', { id: person.id, name: d.name, email: d.email, type: d.type });
            await load(); toast('Borrower updated');
            return null;
          }
        });
      }
      if (del) {
        const person = all.find(p => p.id === del.dataset.del);
        if (!confirm('Delete ' + person.name + '?')) return;
        try { await post('borrowers/delete', { id: person.id }); await load(); toast('Borrower deleted'); }
        catch (ex) { toast(ex.message); }
      }
    });

    ['input', 'change'].forEach(ev => { $('#personSearch').addEventListener(ev, render); $('#personType').addEventListener(ev, render); });
    await load();
  };

  /* ---------- Counter ---------- */
  pages.counter = async function () {
    async function fill() {
      const [people, booksData, hist, lists] = await Promise.all([get('borrowers'), get('books'), get('history'), get('waitlists')]);
      const books = booksData.books;
      const who = people.map(p => '<option value="' + p.id + '">' + esc(p.name) + ' (' + esc(p.type) + ')</option>').join('');
      $('#coBorrower').innerHTML = '<option value="">Select a borrower…</option>' + who;
      $('#wlBorrower').innerHTML = '<option value="">Select a borrower…</option>' + who;
      $('#coBook').innerHTML = '<option value="">Select an available book…</option>' + books.filter(b => b.available > 0)
        .map(b => '<option value="' + esc(b.isbn) + '">' + esc(b.title) + ' — ' + b.available + ' in</option>').join('');
      const none = books.filter(b => b.available === 0);
      $('#wlBook').innerHTML = '<option value="">' + (none.length ? 'Select a book…' : 'Every book has a copy on the shelf') + '</option>' +
        none.map(b => '<option value="' + esc(b.isbn) + '">' + esc(b.title) + (b.waiting ? ' — ' + b.waiting + ' waiting' : '') + '</option>').join('');

      const rows = hist.filter(r => r.status !== 'returned').sort((a, b) => a.dueDate.localeCompare(b.dueDate));
      $('#outCount').textContent = plural(rows.length, 'book') + ' out';
      $('#outBody').innerHTML = rows.length ? rows.map(r =>
        '<tr><td><strong>' + esc(r.title) + '</strong><small>' + esc(r.borrowerName) + '</small></td><td>' + fmt(r.dueDate) + '</td><td>' + statusPill(r) +
        (r.fine > 0 ? '<small>' + r.daysOverdue + 'd late · ' + peso(r.fine) + '</small>' : '') +
        '</td><td class="actions"><button class="btn btn-primary btn-sm" data-isbn="' + esc(r.isbn) + '" data-bid="' + esc(r.borrowerId) + '">Return</button></td></tr>').join('')
        : '<tr><td colspan="4" class="empty">Nothing is checked out.</td></tr>';

      $('#waitLists').innerHTML = lists.length ? lists.map(l =>
        '<div class="wl-item"><strong>' + esc(l.title) + '</strong><ol>' + l.waiting.map(w => '<li>' + esc(w.name) + '</li>').join('') + '</ol></div>').join('')
        : '<p class="count-line">Nobody is waiting for a book.</p>';
    }

    function say(box, ok, text) { box.hidden = false; box.className = 'form-msg ' + (ok ? 'ok' : 'err'); box.textContent = text; }

    $('#checkoutForm').addEventListener('submit', async e => {
      e.preventDefault();
      const f = e.target, msg = $('#coMsg');
      if (!f.borrower.value || !f.book.value) return say(msg, false, 'Please choose a borrower and a book.');
      try {
        const r = await post('borrow', { isbn: f.book.value, borrowerId: f.borrower.value, days: f.days.value });
        say(msg, true, r.message);
        f.reset(); await fill();
      } catch (ex) { say(msg, false, ex.message); }
    });

    $('#waitForm').addEventListener('submit', async e => {
      e.preventDefault();
      const f = e.target, msg = $('#wlMsg');
      if (!f.borrower.value || !f.book.value) return say(msg, false, 'Please choose a book and a borrower.');
      try {
        const r = await post('waitlist', { isbn: f.book.value, borrowerId: f.borrower.value });
        say(msg, true, r.message);
        f.reset(); await fill();
      } catch (ex) { say(msg, false, ex.message); }
    });

    $('#outBody').addEventListener('click', async e => {
      const b = e.target.closest('[data-isbn]');
      if (!b) return;
      try { const r = await post('return', { isbn: b.dataset.isbn, borrowerId: b.dataset.bid }); toast(r.message); await fill(); }
      catch (ex) { toast(ex.message); }
    });

    $('#undoBtn').addEventListener('click', async () => {
      try { const r = await post('undo'); toast(r.message); await fill(); }
      catch (ex) { toast(ex.message); }
    });

    await fill();
  };

  /* ---------- History ---------- */
  pages.history = async function () {
    const all = await get('history');
    function render() {
      const q = $('#histSearch').value.trim().toLowerCase(), st = $('#histStatus').value;
      const rows = all.filter(r => (!st || statusLabel(r) === st) && (!q || (r.title + ' ' + r.borrowerName + ' ' + r.isbn).toLowerCase().includes(q)));
      $('#histCount').textContent = plural(rows.length, 'record');
      $('#histBody').innerHTML = rows.length ? rows.map(r =>
        '<tr><td><strong>' + esc(r.title) + '</strong></td><td>' + esc(r.borrowerName) + '</td><td>' + fmt(r.borrowDate) + '</td><td>' + fmt(r.dueDate) + '</td><td>' + fmt(r.returnDate) + '</td><td>' + (r.fine > 0 ? peso(r.fine) : '—') + '</td><td>' + statusPill(r) + '</td></tr>').join('')
        : '<tr><td colspan="7" class="empty">No records found.</td></tr>';
    }
    ['input', 'change'].forEach(ev => { $('#histSearch').addEventListener(ev, render); $('#histStatus').addEventListener(ev, render); });
    render();
  };

  /* ================= Boot ================= */
  async function whoAmI() {
    try { return await request('GET', 'me', null, true); } catch (e) { return null; }
  }

  (async function boot() {
    const page = document.body.dataset.page;
    const me = await whoAmI();
    if (page === 'landing') { pages.landing(me); return; }
    if (page === 'auth') {
      if (me) { location.replace('dashboard.html'); return; }
      pages.auth(); return;
    }
    if (!me) { location.replace('auth.html'); return; }
    buildShell(page, me);
    try { await pages[page](me); } catch (e) { toast(e.message); }
  })();
})();
