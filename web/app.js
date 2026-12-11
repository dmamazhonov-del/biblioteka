(function () {
  'use strict';

  // ================================================================ настройки и API-клиент
  const params = new URLSearchParams(location.search);
  const API = (params.get('api') || localStorage.getItem('apiUrl') || window.LIBRARY_CONFIG.apiUrl).replace(/\/+$/, '');

  class ApiError extends Error {
    constructor(message, status) { super(message); this.status = status; }
  }

  async function api(method, path, body) {
    let res;
    try {
      res = await fetch(API + path, {
        method,
        headers: body ? { 'Content-Type': 'application/json' } : {},
        body: body ? JSON.stringify(body) : undefined
      });
    } catch (e) {
      throw new ApiError('Сервер API недоступен. Если он «спал», подождите минуту и повторите.', 0);
    }
    if (res.status === 204) return null;
    let data = null;
    try { data = await res.json(); } catch (e) { /* пустое тело */ }
    if (!res.ok) throw new ApiError((data && data.message) || `Ошибка ${res.status}`, res.status);
    return data;
  }

  // ================================================================ мелочи
  const $ = (s, r = document) => r.querySelector(s);
  const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const fmtDate = (iso) => { if (!iso) return '—'; const [y, m, d] = iso.split('-'); return `${d}.${m}.${y}`; };
  const todayIso = () => { const d = new Date(); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`; };
  const daysBetween = (a, b) => Math.round((new Date(b) - new Date(a)) / 86400000);
  const plural = (n, one, few, many) => {
    const m10 = n % 10, m100 = n % 100;
    if (m10 === 1 && m100 !== 11) return one;
    if (m10 >= 2 && m10 <= 4 && (m100 < 12 || m100 > 14)) return few;
    return many;
  };
  const debounce = (fn, ms) => { let t; return (...a) => { clearTimeout(t); t = setTimeout(() => fn(...a), ms); }; };

  function toast(text, type = 'ok') {
    const el = document.createElement('div');
    el.className = `toast ${type === 'error' ? 'error' : ''}`;
    el.textContent = text;
    $('#toasts').appendChild(el);
    setTimeout(() => el.remove(), type === 'error' ? 6000 : 3200);
  }

  // ================================================================ диалог с формой
  // fields — HTML полей; onSubmit(formElement) → Promise. Ошибка API показывается внутри диалога.
  function openForm(title, fieldsHtml, onSubmit, { okText = 'Сохранить', danger = false } = {}) {
    const dlg = $('#dialog');
    const form = $('#dialogForm');
    $('#dialogTitle').textContent = title;
    $('#dialogBody').innerHTML = fieldsHtml;
    $('#dialogError').hidden = true;
    const ok = $('#dialogOk');
    ok.textContent = okText;
    ok.className = `btn ${danger ? 'danger' : 'primary'}`;
    ok.disabled = false;

    form.onsubmit = async (e) => {
      if (e.submitter && e.submitter.value === 'cancel') return;      // закрыть без сохранения
      e.preventDefault();
      ok.disabled = true;
      try {
        await onSubmit(form);
        dlg.close();
      } catch (err) {
        $('#dialogError').textContent = err.message;
        $('#dialogError').hidden = false;
      } finally {
        ok.disabled = false;
      }
    };
    dlg.showModal();
    const first = $('#dialogBody input, #dialogBody select');
    if (first) first.focus();
  }

  const confirmAction = (title, text, action, okText = 'Удалить') =>
    openForm(title, `<p>${esc(text)}</p>`, action, { okText, danger: true });

  // ================================================================ состояние сервера
  const status = {
    el: $('#apiStatus'),
    set(cls, text) { this.el.className = `api-status ${cls}`; this.el.querySelector('span').textContent = text; }
  };

  // Бесплатный сервер засыпает без запросов; первый запрос его будит (~30–60 с)
  async function waitForApi() {
    status.set('waking', 'Подключение…');
    const started = Date.now();
    for (let attempt = 0; ; attempt++) {
      try {
        const ctrl = new AbortController();
        const timer = setTimeout(() => ctrl.abort(), 20000);
        const res = await fetch(API + '/api/authors', { signal: ctrl.signal });
        clearTimeout(timer);
        if (res.ok) { status.set('online', 'Сервер работает'); return true; }
      } catch (e) { /* ещё спит */ }
      if (attempt === 0) status.set('waking', 'Сервер просыпается…');
      if (Date.now() - started > 150000) { status.set('offline', 'Сервер недоступен'); return false; }
      await new Promise((r) => setTimeout(r, 4000));
    }
  }

  // ================================================================ страницы
  const pages = {};
  const ui = {
    books: { title: '', authorId: '', page: 0, size: 10, sort: 'title', dir: 'asc' },
    loans: { readerId: '', mode: 'active' }
  };

  const loadingHtml = '<div class="card"><div class="loading">Загрузка…</div></div>';
  const failHtml = (e) => `<div class="notice bad">${esc(e.message)}</div>`;

  // ---------------------------------------------------------------- Книги
  pages.books = {
    async render(view) {
      const f = ui.books;
      const authors = await api('GET', '/api/authors');
      view.innerHTML = `
        <div class="page-head">
          <div><h1>Книги</h1><p>Каталог с поиском, фильтром по автору и постраничным выводом</p></div>
          <button class="btn primary" id="addBook" ${authors.length ? '' : 'disabled title="Сначала добавьте автора"'}>+ Добавить книгу</button>
        </div>
        <div class="card">
          <div class="toolbar">
            <input class="input search" id="bTitle" type="search" placeholder="Поиск по названию" value="${esc(f.title)}">
            <select class="select" id="bAuthor">
              <option value="">Все авторы</option>
              ${authors.map((a) => `<option value="${a.id}" ${String(a.id) === String(f.authorId) ? 'selected' : ''}>${esc(a.fullName)}</option>`).join('')}
            </select>
            <span class="grow"></span>
            <select class="select" id="bSize" aria-label="Книг на странице">
              ${[5, 10, 20, 50].map((n) => `<option value="${n}" ${n === f.size ? 'selected' : ''}>по ${n}</option>`).join('')}
            </select>
          </div>
          <div id="bTable">${'<div class="loading">Загрузка…</div>'}</div>
        </div>`;

      $('#bTitle').addEventListener('input', debounce((e) => { f.title = e.target.value; f.page = 0; this.load(); }, 300));
      $('#bAuthor').addEventListener('change', (e) => { f.authorId = e.target.value; f.page = 0; this.load(); });
      $('#bSize').addEventListener('change', (e) => { f.size = Number(e.target.value); f.page = 0; this.load(); });
      $('#addBook').addEventListener('click', () => this.form(null, authors));
      $('#bTable').addEventListener('click', (e) => {
        const s = e.target.closest('[data-sort]');
        if (s) { if (f.sort === s.dataset.sort) f.dir = f.dir === 'asc' ? 'desc' : 'asc'; else { f.sort = s.dataset.sort; f.dir = 'asc'; } return this.load(); }
        const p = e.target.closest('[data-page]');
        if (p) { f.page = Number(p.dataset.page); return this.load(); }
        const ed = e.target.closest('[data-edit]');
        if (ed) return this.form(this.rows.find((b) => b.id === Number(ed.dataset.edit)), authors);
        const dl = e.target.closest('[data-del]');
        if (dl) {
          const b = this.rows.find((x) => x.id === Number(dl.dataset.del));
          confirmAction('Удалить книгу?', `«${b.title}» будет удалена вместе с закрытой историей выдач.`, async () => {
            await api('DELETE', `/api/books/${b.id}`); toast('Книга удалена'); this.load();
          });
        }
      });
      await this.load();
    },

    async load() {
      const f = ui.books;
      const q = new URLSearchParams({ page: f.page, size: f.size, sort: `${f.sort},${f.dir}` });
      if (f.title.trim()) q.set('title', f.title.trim());
      if (f.authorId) q.set('authorId', f.authorId);
      const box = $('#bTable');
      if (!box) return;
      try {
        const page = await api('GET', `/api/books?${q}`);
        if (page.totalPages && f.page >= page.totalPages) { f.page = page.totalPages - 1; return this.load(); }
        this.rows = page.content;
        const th = (key, label, cls = '') =>
          `<th class="sortable ${cls}" data-sort="${key}">${label} ${f.sort === key ? (f.dir === 'asc' ? '↑' : '↓') : ''}</th>`;
        box.innerHTML = page.content.length ? `
          <div class="table-wrap"><table>
            <thead><tr>${th('title', 'Название')}${th('isbn', 'ISBN')}${th('publishYear', 'Год', 'num')}${th('availableCopies', 'Свободно')}<th></th></tr></thead>
            <tbody>${page.content.map((b) => {
              const pct = b.totalCopies ? (b.availableCopies / b.totalCopies) * 100 : 0;
              return `<tr>
                <td><div class="title-cell">${esc(b.title)}</div><div class="sub">${esc(b.authorName)}</div></td>
                <td class="mono">${esc(b.isbn)}</td>
                <td class="num">${b.publishYear}</td>
                <td><span class="copies"><span class="bar"><i class="${b.availableCopies ? '' : 'none'}" style="width:${b.availableCopies ? pct : 100}%"></i></span>${b.availableCopies} из ${b.totalCopies}</span></td>
                <td class="actions"><button class="btn ghost sm" data-edit="${b.id}">Изменить</button><button class="btn danger sm" data-del="${b.id}">Удалить</button></td>
              </tr>`;
            }).join('')}</tbody>
          </table></div>
          <div class="pager">
            <span>${page.totalElements} ${plural(page.totalElements, 'книга', 'книги', 'книг')} · страница ${page.page + 1} из ${Math.max(page.totalPages, 1)}</span>
            <span class="btns">
              <button class="btn ghost sm" data-page="${page.page - 1}" ${page.page <= 0 ? 'disabled' : ''}>← Назад</button>
              <button class="btn ghost sm" data-page="${page.page + 1}" ${page.page + 1 >= page.totalPages ? 'disabled' : ''}>Вперёд →</button>
            </span>
          </div>`
          : `<div class="empty">${f.title || f.authorId ? 'По фильтру ничего не найдено' : 'Книг пока нет'}</div>`;
      } catch (e) { box.innerHTML = failHtml(e); }
    },

    form(book, authors) {
      openForm(book ? 'Изменить книгу' : 'Новая книга', `
        <label><span>Название</span><input class="input" name="title" required value="${esc(book?.title)}"></label>
        <label><span>Автор</span><select class="select" name="authorId">
          ${authors.map((a) => `<option value="${a.id}" ${a.id === book?.authorId ? 'selected' : ''}>${esc(a.fullName)}</option>`).join('')}
        </select></label>
        <div class="two">
          <label><span>ISBN</span><input class="input" name="isbn" required value="${esc(book?.isbn)}"></label>
          <label><span>Год издания</span><input class="input" name="publishYear" type="number" min="1" value="${book?.publishYear ?? ''}"></label>
        </div>
        <label><span>Всего экземпляров</span><input class="input" name="totalCopies" type="number" min="1" value="${book?.totalCopies ?? 1}"></label>`,
      async (form) => {
        const body = {
          title: form.title.value.trim(), isbn: form.isbn.value.trim(), authorId: Number(form.authorId.value),
          publishYear: form.publishYear.value ? Number(form.publishYear.value) : null,
          totalCopies: form.totalCopies.value ? Number(form.totalCopies.value) : null
        };
        if (book) await api('PUT', `/api/books/${book.id}`, body); else await api('POST', '/api/books', body);
        toast(book ? 'Книга обновлена' : 'Книга добавлена');
        this.load();
      });
    }
  };

  // ---------------------------------------------------------------- Авторы
  pages.authors = {
    async render(view) {
      const authors = await api('GET', '/api/authors');
      authors.sort((a, b) => a.fullName.localeCompare(b.fullName, 'ru'));
      view.innerHTML = `
        <div class="page-head">
          <div><h1>Авторы</h1><p>Автора нельзя удалить, пока у него есть книги</p></div>
          <button class="btn primary" id="addAuthor">+ Добавить автора</button>
        </div>
        <div class="card">${authors.length ? `
          <div class="table-wrap"><table>
            <thead><tr><th>ФИО</th><th class="num">Год рождения</th><th></th></tr></thead>
            <tbody>${authors.map((a) => `<tr>
              <td class="title-cell">${esc(a.fullName)}</td>
              <td class="num">${a.birthYear}</td>
              <td class="actions">
                <a class="btn ghost sm" href="#/books?author=${a.id}" style="display:inline-flex;align-items:center;text-decoration:none">Книги</a>
                <button class="btn ghost sm" data-edit="${a.id}">Изменить</button>
                <button class="btn danger sm" data-del="${a.id}">Удалить</button>
              </td></tr>`).join('')}</tbody>
          </table></div>` : '<div class="empty">Авторов пока нет</div>'}
        </div>`;

      const form = (a) => openForm(a ? 'Изменить автора' : 'Новый автор', `
        <label><span>ФИО</span><input class="input" name="fullName" value="${esc(a?.fullName)}"></label>
        <label><span>Год рождения</span><input class="input" name="birthYear" type="number" min="1" value="${a?.birthYear ?? ''}"></label>`,
      async (f) => {
        const body = { fullName: f.fullName.value.trim(), birthYear: f.birthYear.value ? Number(f.birthYear.value) : null };
        if (a) await api('PUT', `/api/authors/${a.id}`, body); else await api('POST', '/api/authors', body);
        toast(a ? 'Автор обновлён' : 'Автор добавлен');
        render();
      });

      $('#addAuthor').addEventListener('click', () => form(null));
      view.querySelector('.card').addEventListener('click', (e) => {
        const ed = e.target.closest('[data-edit]');
        if (ed) return form(authors.find((a) => a.id === Number(ed.dataset.edit)));
        const dl = e.target.closest('[data-del]');
        if (dl) {
          const a = authors.find((x) => x.id === Number(dl.dataset.del));
          confirmAction('Удалить автора?', `${a.fullName} будет удалён.`, async () => {
            await api('DELETE', `/api/authors/${a.id}`); toast('Автор удалён'); render();
          });
        }
      });
    }
  };

  // ---------------------------------------------------------------- Читатели
  pages.readers = {
    async render(view) {
      const readers = await api('GET', '/api/readers');
      readers.sort((a, b) => a.fullName.localeCompare(b.fullName, 'ru'));
      view.innerHTML = `
        <div class="page-head">
          <div><h1>Читатели</h1><p>Email у каждого читателя уникален</p></div>
          <button class="btn primary" id="addReader">+ Зарегистрировать</button>
        </div>
        <div class="card">${readers.length ? `
          <div class="table-wrap"><table>
            <thead><tr><th>ФИО</th><th>Email</th><th>Телефон</th><th></th></tr></thead>
            <tbody>${readers.map((r) => `<tr>
              <td class="title-cell">${esc(r.fullName)}</td>
              <td>${esc(r.email)}</td>
              <td class="mono">${esc(r.phone)}</td>
              <td class="actions">
                <a class="btn ghost sm" href="#/loans?reader=${r.id}" style="display:inline-flex;align-items:center;text-decoration:none">Выдачи</a>
                <button class="btn ghost sm" data-edit="${r.id}">Изменить</button>
                <button class="btn danger sm" data-del="${r.id}">Удалить</button>
              </td></tr>`).join('')}</tbody>
          </table></div>` : '<div class="empty">Читателей пока нет</div>'}
        </div>`;

      const form = (r) => openForm(r ? 'Изменить читателя' : 'Новый читатель', `
        <label><span>ФИО</span><input class="input" name="fullName" value="${esc(r?.fullName)}"></label>
        <label><span>Email</span><input class="input" name="email" type="email" value="${esc(r?.email)}"></label>
        <label><span>Телефон</span><input class="input" name="phone" placeholder="+7 700 000 0000" value="${esc(r?.phone)}"></label>`,
      async (f) => {
        const body = { fullName: f.fullName.value.trim(), email: f.email.value.trim(), phone: f.phone.value.trim() };
        if (r) await api('PUT', `/api/readers/${r.id}`, body); else await api('POST', '/api/readers', body);
        toast(r ? 'Данные читателя обновлены' : 'Читатель зарегистрирован');
        render();
      });

      $('#addReader').addEventListener('click', () => form(null));
      view.querySelector('.card').addEventListener('click', (e) => {
        const ed = e.target.closest('[data-edit]');
        if (ed) return form(readers.find((r) => r.id === Number(ed.dataset.edit)));
        const dl = e.target.closest('[data-del]');
        if (dl) {
          const r = readers.find((x) => x.id === Number(dl.dataset.del));
          confirmAction('Удалить читателя?', `${r.fullName} будет удалён вместе с закрытой историей выдач.`, async () => {
            await api('DELETE', `/api/readers/${r.id}`); toast('Читатель удалён'); render();
          });
        }
      });
    }
  };

  // ---------------------------------------------------------------- Выдачи
  pages.loans = {
    async render(view) {
      const f = ui.loans;
      const [readers, books] = await Promise.all([
        api('GET', '/api/readers'),
        api('GET', '/api/books?size=100&sort=title,asc')
      ]);
      readers.sort((a, b) => a.fullName.localeCompare(b.fullName, 'ru'));
      this.readers = readers;
      const modes = [['active', 'На руках'], ['overdue', 'Просроченные'], ['returned', 'Возвращённые'], ['all', 'Все']];

      view.innerHTML = `
        <div class="page-head">
          <div><h1>Выдачи</h1><p>Срок — 14 дней. Не больше 3 книг на руках, с просрочкой новую не выдать.</p></div>
        </div>
        <div class="card">
          <form class="issue" id="issueForm">
            <label><span>Читатель</span><select class="select" name="readerId" required>
              <option value="">— выберите —</option>
              ${readers.map((r) => `<option value="${r.id}" ${String(r.id) === String(f.readerId) ? 'selected' : ''}>${esc(r.fullName)}</option>`).join('')}
            </select></label>
            <label><span>Книга</span><select class="select" name="bookId" required>
              <option value="">— выберите —</option>
              ${books.content.map((b) => `<option value="${b.id}">${esc(b.title)} — ${esc(b.authorName)} (свободно ${b.availableCopies})</option>`).join('')}
            </select></label>
            <button class="btn primary" type="submit">Выдать книгу</button>
          </form>
          <div class="toolbar">
            <span class="seg" id="modeSeg">${modes.map(([k, l]) => `<button type="button" data-mode="${k}" class="${f.mode === k ? 'on' : ''}">${l}</button>`).join('')}</span>
            <select class="select" id="lReader" ${f.mode === 'overdue' ? 'disabled' : ''}>
              <option value="">Все читатели</option>
              ${readers.map((r) => `<option value="${r.id}" ${String(r.id) === String(f.readerId) ? 'selected' : ''}>${esc(r.fullName)}</option>`).join('')}
            </select>
          </div>
          <div id="lTable"><div class="loading">Загрузка…</div></div>
        </div>`;

      $('#issueForm').addEventListener('submit', async (e) => {
        e.preventDefault();
        const form = e.target;
        if (!form.readerId.value || !form.bookId.value) { toast('Выберите читателя и книгу', 'error'); return; }
        try {
          const loan = await api('POST', '/api/loans', { readerId: Number(form.readerId.value), bookId: Number(form.bookId.value) });
          toast(`«${loan.bookTitle}» выдана до ${fmtDate(loan.dueDate)}`);
          this.render(view);
        } catch (err) { toast(err.message, 'error'); }
      });
      $('#modeSeg').addEventListener('click', (e) => {
        const b = e.target.closest('[data-mode]');
        if (!b) return;
        f.mode = b.dataset.mode;
        view.querySelectorAll('#modeSeg button').forEach((x) => x.classList.toggle('on', x === b));
        $('#lReader').disabled = f.mode === 'overdue';
        this.load();
      });
      $('#lReader').addEventListener('change', (e) => { f.readerId = e.target.value; this.load(); });
      $('#lTable').addEventListener('click', (e) => {
        const r = e.target.closest('[data-return]');
        if (!r) return;
        const loan = this.rows.find((l) => l.id === Number(r.dataset.return));
        confirmAction('Вернуть книгу?', `«${loan.bookTitle}» — ${loan.readerName}.`, async () => {
          await api('POST', `/api/loans/${loan.id}/return`);
          toast('Книга возвращена');
          this.render(view);
        }, 'Вернуть');
      });
      await this.load();
    },

    async load() {
      const f = ui.loans;
      const box = $('#lTable');
      try {
        let rows;
        if (f.mode === 'overdue') rows = await api('GET', '/api/loans/overdue');
        else {
          const q = new URLSearchParams();
          if (f.readerId) q.set('readerId', f.readerId);
          if (f.mode === 'active') q.set('active', 'true');
          if (f.mode === 'returned') q.set('active', 'false');
          rows = await api('GET', `/api/loans?${q}`);
        }
        rows.sort((a, b) => b.loanDate.localeCompare(a.loanDate) || b.id - a.id);
        this.rows = rows;
        const today = todayIso();
        box.innerHTML = rows.length ? `
          <div class="table-wrap"><table>
            <thead><tr><th>Книга</th><th>Читатель</th><th>Выдана</th><th>Срок</th><th>Статус</th><th></th></tr></thead>
            <tbody>${rows.map((l) => {
              let tag;
              if (l.returnDate) tag = `<span class="tag muted">возвращена ${fmtDate(l.returnDate)}</span>`;
              else if (l.dueDate < today) { const d = daysBetween(l.dueDate, today); tag = `<span class="tag bad">просрочена на ${d} ${plural(d, 'день', 'дня', 'дней')}</span>`; }
              else { const d = daysBetween(today, l.dueDate); tag = `<span class="tag ${d <= 2 ? 'warn' : 'ok'}">на руках · ${d === 0 ? 'сдать сегодня' : `ещё ${d} ${plural(d, 'день', 'дня', 'дней')}`}</span>`; }
              return `<tr>
                <td class="title-cell">${esc(l.bookTitle)}</td>
                <td>${esc(l.readerName)}</td>
                <td>${fmtDate(l.loanDate)}</td>
                <td>${fmtDate(l.dueDate)}</td>
                <td>${tag}</td>
                <td class="actions">${l.returnDate ? '' : `<button class="btn ghost sm" data-return="${l.id}">Вернуть</button>`}</td>
              </tr>`;
            }).join('')}</tbody>
          </table></div>` : '<div class="empty">Выдач нет</div>';
      } catch (e) { box.innerHTML = failHtml(e); }
    }
  };

  // ---------------------------------------------------------------- Об API
  pages.about = {
    async render(view) {
      const rows = [
        ['GET POST', '/api/authors', 'список / добавить автора'],
        ['GET PUT DELETE', '/api/authors/{id}', 'один автор / изменить / удалить'],
        ['GET', '/api/books?page&size&sort&title&authorId', 'книги с пагинацией и фильтрами'],
        ['POST', '/api/books', 'добавить книгу'],
        ['GET PUT DELETE', '/api/books/{id}', 'одна книга / изменить / удалить'],
        ['GET POST', '/api/readers', 'список / зарегистрировать читателя'],
        ['GET PUT DELETE', '/api/readers/{id}', 'один читатель / изменить / удалить'],
        ['POST', '/api/loans', 'выдать книгу (readerId, bookId)'],
        ['POST', '/api/loans/{id}/return', 'вернуть книгу'],
        ['GET', '/api/loans?readerId&active', 'выдачи с фильтрами'],
        ['GET', '/api/loans/overdue', 'просроченные выдачи']
      ];
      view.innerHTML = `
        <div class="page-head"><div><h1>Об API</h1><p>Этот сайт — клиент к REST API на Spring Boot</p></div></div>
        <div class="about">
          <div class="card">
            <h2>Эндпоинты</h2>
            <div class="table-wrap"><table class="endpoints"><tbody>
              ${rows.map(([m, p, d]) => `<tr><td>${m}</td><td>${esc(p)}</td><td class="sub">${d}</td></tr>`).join('')}
            </tbody></table></div>
          </div>
          <div>
            <div class="card">
              <h2>Сервер</h2>
              <p class="sub">Сейчас используется:</p>
              <p><code>${esc(API)}</code></p>
              <p class="sub">Документация и «живые» запросы: <a href="${esc(API)}/swagger-ui.html" target="_blank" rel="noopener">Swagger UI ↗</a></p>
              <form class="field-row" id="apiForm">
                <input class="input" name="url" placeholder="https://…" value="${esc(API)}" aria-label="Адрес API">
                <button class="btn ghost" type="submit">Сменить</button>
              </form>
              <p class="sub" style="margin-top:8px">Адрес сохраняется в этом браузере. Пустое поле — вернуть адрес по умолчанию.</p>
            </div>
            <div class="card rules">
              <h3>Бизнес-правила</h3>
              <ul>
                <li>нет свободных экземпляров → 409</li>
                <li>не больше 3 невозвращённых книг → 409</li>
                <li>просрочка блокирует новую выдачу → 409</li>
                <li>повторный возврат → 409</li>
                <li>дубликат ISBN или email → 409</li>
                <li>totalCopies меньше выданных → 400</li>
              </ul>
            </div>
          </div>
        </div>`;
      $('#apiForm').addEventListener('submit', (e) => {
        e.preventDefault();
        const v = e.target.url.value.trim();
        if (v) localStorage.setItem('apiUrl', v); else localStorage.removeItem('apiUrl');
        location.href = location.pathname + '#/about';
        location.reload();
      });
    }
  };

  // ================================================================ маршрутизация
  function route() {
    const [path, query] = location.hash.replace(/^#\/?/, '').split('?');
    const name = pages[path] ? path : 'books';
    const q = new URLSearchParams(query || '');
    if (name === 'books' && q.has('author')) { ui.books.authorId = q.get('author'); ui.books.page = 0; }
    if (name === 'loans' && q.has('reader')) { ui.loans.readerId = q.get('reader'); ui.loans.mode = 'all'; }
    return name;
  }

  let renderSeq = 0;
  async function render() {
    const name = route();
    const seq = ++renderSeq;
    document.querySelectorAll('#tabs a').forEach((a) => a.classList.toggle('active', a.dataset.route === name));
    const old = $('#view');
    const view = old.cloneNode(false);                // сбрасываем старые обработчики
    old.replaceWith(view);
    view.innerHTML = loadingHtml;
    try {
      await pages[name].render(view);
    } catch (e) {
      if (seq === renderSeq) view.innerHTML = failHtml(e);
    }
  }

  $('#swaggerLink').href = API + '/swagger-ui.html';
  window.addEventListener('hashchange', render);
  if (route() === 'about') render();                 // настройки адреса доступны и без сервера
  else $('#view').innerHTML = `<div class="notice">Подключаемся к серверу API… На бесплатном тарифе сервер засыпает без запросов, первое пробуждение занимает до минуты.</div>`;
  waitForApi().then((ok) => {
    if (ok) { if (route() !== 'about') render(); }
    else if (route() !== 'about') {
      $('#view').innerHTML = `<div class="notice bad">Не удалось связаться с API по адресу <code>${esc(API)}</code>. Обновите страницу через минуту или смените адрес на вкладке <a href="#/about">«Об API»</a>.</div>`;
    }
  });
})();
