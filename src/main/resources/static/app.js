(function () {
  const AUTH_KEY = 'kb_basic_auth';
  const SEL_KEY = 'kb_selected_folder';

  const el = (id) => document.getElementById(id);

  let authHeader = sessionStorage.getItem(AUTH_KEY) || '';
  let selectedFolderId = sessionStorage.getItem(SEL_KEY) || '';
  let isAdmin = false;
  let foldersCache = [];

  function showMessage(text, type) {
    const box = el('message');
    box.textContent = text || '';
    box.classList.toggle('hidden', !text);
    box.classList.remove('error', 'success');
    if (type) box.classList.add(type);
  }

  function authHeaders() {
    const h = { Accept: 'application/json' };
    if (authHeader) h.Authorization = authHeader;
    return h;
  }

  async function parseError(res) {
    try {
      const data = await res.json();
      if (data && data.error && data.error.message) return data.error.message;
    } catch (_) {
      /* ignore */
    }
    return res.statusText || 'Произошла ошибка';
  }

  async function api(path, options = {}) {
    const res = await fetch(path, {
      ...options,
      headers: { ...authHeaders(), ...(options.headers || {}) },
    });
    if (res.status === 401) {
      logout();
      showMessage('Сессия истекла или неверные учётные данные. Войдите снова.', 'error');
      throw new Error('unauthorized');
    }
    if (!res.ok) {
      const msg = await parseError(res);
      throw new Error(msg);
    }
    const ct = res.headers.get('content-type') || '';
    if (ct.includes('application/json')) return res.json();
    return res;
  }

  function login() {
    const u = el('username').value.trim();
    const p = el('password').value;
    if (!u || !p) {
      showMessage('Введите логин и пароль', 'error');
      return;
    }
    authHeader = 'Basic ' + btoa(unescape(encodeURIComponent(u + ':' + p)));
    sessionStorage.setItem(AUTH_KEY, authHeader);
    bootstrap();
  }

  function logout() {
    authHeader = '';
    sessionStorage.removeItem(AUTH_KEY);
    sessionStorage.removeItem(SEL_KEY);
    selectedFolderId = '';
    el('workspace').classList.add('hidden');
    el('btn-logout').classList.add('hidden');
    el('user-label').classList.add('hidden');
    el('btn-login').classList.remove('hidden');
    el('username').value = '';
    el('password').value = '';
    isAdmin = false;
    el('admin-toolbar').classList.add('hidden');
  }

  function renderFolders(folders) {
    foldersCache = folders;
    const ul = el('folder-list');
    ul.innerHTML = '';
    folders.forEach((f) => {
      const li = document.createElement('li');
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'folder-btn' + (f.id === selectedFolderId ? ' active' : '');
      btn.innerHTML =
        '<span class="folder-name">' +
        escapeHtml(f.name) +
        '</span><span class="folder-meta">' +
        f.documentCount +
        ' док.</span>';
      btn.addEventListener('click', () => selectFolder(f.id));
      li.appendChild(btn);
      ul.appendChild(li);
    });
  }

  function escapeHtml(s) {
    return String(s)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  async function selectFolder(folderId) {
    selectedFolderId = folderId;
    sessionStorage.setItem(SEL_KEY, folderId);
    renderFolders(foldersCache);
    const folder = foldersCache.find((x) => x.id === folderId);
    el('documents-title').textContent = folder ? folder.name : 'Документы';
    showMessage('');
    try {
      const data = await api('/api/v1/documents?folderId=' + encodeURIComponent(folderId));
      renderDocuments(data.body.documents || []);
    } catch (e) {
      if (e.message !== 'unauthorized') showMessage(e.message, 'error');
    }
  }

  function renderDocuments(docs) {
    const ul = el('document-list');
    ul.innerHTML = '';
    if (!docs.length) {
      const li = document.createElement('li');
      li.textContent = 'Нет документов';
      li.className = 'doc-meta';
      ul.appendChild(li);
      return;
    }
    docs.forEach((d) => {
      const li = document.createElement('li');
      const left = document.createElement('div');
      left.innerHTML =
        '<div class="doc-name">' +
        escapeHtml(d.fileName) +
        '</div><div class="doc-meta">' +
        escapeHtml(d.createdAt || '') +
        '</div>';

      const actions = document.createElement('div');
      actions.className = 'doc-actions';

      const dl = document.createElement('button');
      dl.type = 'button';
      dl.textContent = 'Скачать';
      dl.addEventListener('click', () => downloadDoc(d.fileGuid, d.fileName));
      actions.appendChild(dl);

      if (isAdmin) {
        const sel = document.createElement('select');
        sel.className = 'move-select';
        const opt0 = document.createElement('option');
        opt0.value = '';
        opt0.textContent = 'Переместить в…';
        sel.appendChild(opt0);
        foldersCache.forEach((f) => {
          if (f.id === d.folderId) return;
          const opt = document.createElement('option');
          opt.value = f.id;
          opt.textContent = f.name;
          sel.appendChild(opt);
        });
        sel.addEventListener('change', () => {
          if (!sel.value) return;
          moveDoc(d.fileGuid, sel.value);
          sel.value = '';
        });
        actions.appendChild(sel);

        const del = document.createElement('button');
        del.type = 'button';
        del.className = 'danger';
        del.textContent = 'Удалить';
        del.addEventListener('click', () => deleteDoc(d.fileGuid));
        actions.appendChild(del);
      }

      li.appendChild(left);
      li.appendChild(actions);
      ul.appendChild(li);
    });
  }

  async function downloadDoc(fileGuid, fileName) {
    showMessage('');
    try {
      const res = await fetch(
        '/api/v1/download?fileGuid=' + encodeURIComponent(fileGuid),
        { headers: authHeaders() }
      );
      if (res.status === 401) {
        logout();
        showMessage('Сессия истекла. Войдите снова.', 'error');
        return;
      }
      if (!res.ok) {
        showMessage(await parseError(res), 'error');
        return;
      }
      const blob = await res.blob();
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = fileName || 'document';
      a.click();
      URL.revokeObjectURL(url);
    } catch (e) {
      showMessage(e.message || 'Ошибка скачивания', 'error');
    }
  }

  async function deleteDoc(fileGuid) {
    if (!confirm('Удалить документ?')) return;
    showMessage('');
    try {
      await api('/api/v1/delete?fileGuid=' + encodeURIComponent(fileGuid), { method: 'POST' });
      showMessage('Документ удалён', 'success');
      await refreshFoldersAndDocuments();
    } catch (e) {
      if (e.message !== 'unauthorized') showMessage(e.message, 'error');
    }
  }

  async function moveDoc(fileGuid, newFolderId) {
    showMessage('');
    try {
      const body = new URLSearchParams();
      body.set('fileGuid', fileGuid);
      body.set('newFolderId', newFolderId);
      await api('/api/v1/move', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: body.toString(),
      });
      showMessage('Документ перемещён', 'success');
      await refreshFoldersAndDocuments();
    } catch (e) {
      if (e.message !== 'unauthorized') showMessage(e.message, 'error');
    }
  }

  async function refreshFoldersAndDocuments() {
    const data = await api('/api/v1/folders');
    renderFolders(data.body.folders || []);
    if (selectedFolderId && data.body.folders.some((f) => f.id === selectedFolderId)) {
      await selectFolder(selectedFolderId);
    } else if (data.body.folders.length) {
      await selectFolder(data.body.folders[0].id);
    }
  }

  async function onUploadChange(ev) {
    const file = ev.target.files && ev.target.files[0];
    ev.target.value = '';
    if (!file || !selectedFolderId) return;
    const ext = file.name.split('.').pop().toLowerCase();
    if (ext !== 'pdf' && ext !== 'docx') {
      showMessage('Допустимы только файлы PDF и DOCX', 'error');
      return;
    }
    const fileGuid = crypto.randomUUID();
    const fd = new FormData();
    fd.append('folderId', selectedFolderId);
    fd.append('fileGuid', fileGuid);
    fd.append('file', file);
    showMessage('');
    try {
      const res = await fetch('/api/v1/create', {
        method: 'POST',
        headers: authHeaders(),
        body: fd,
      });
      if (res.status === 401) {
        logout();
        showMessage('Сессия истекла. Войдите снова.', 'error');
        return;
      }
      if (!res.ok) {
        showMessage(await parseError(res), 'error');
        return;
      }
      showMessage('Файл загружен', 'success');
      await refreshFoldersAndDocuments();
    } catch (e) {
      showMessage(e.message || 'Ошибка загрузки', 'error');
    }
  }

  async function bootstrap() {
    showMessage('');
    try {
      const me = await api('/api/v1/me');
      isAdmin = !!(me.body && me.body.admin);
      el('admin-toolbar').classList.toggle('hidden', !isAdmin);
      el('user-label').textContent = me.body.username || '';
      el('user-label').classList.remove('hidden');
      el('btn-logout').classList.remove('hidden');
      el('btn-login').classList.add('hidden');

      await refreshFoldersAndDocuments();
      el('workspace').classList.remove('hidden');
    } catch (e) {
      if (e.message === 'unauthorized') return;
      showMessage(e.message || 'Не удалось загрузить данные', 'error');
      logout();
    }
  }

  el('btn-login').addEventListener('click', login);
  el('btn-logout').addEventListener('click', () => {
    logout();
    showMessage('Вы вышли', 'success');
  });
  el('file-input').addEventListener('change', onUploadChange);

  if (authHeader) {
    bootstrap();
  }
})();
