(function () {
  'use strict';
  var html = document.documentElement;
  var root = html.dataset.root, here = html.dataset.here, lang = html.lang === 'en' ? 'en' : 'pt';
  var $ = function (s, e) { return (e || document).querySelector(s); };
  var all = function (s, e) { return Array.prototype.slice.call((e || document).querySelectorAll(s)); };
  var plain = function (s) { return s.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, ''); };

  // Idioma: guarda a escolha e continua no mesmo assunto.
  all('.langs a').forEach(function (a) {
    a.addEventListener('click', function () {
      try { localStorage.setItem('gf-lang', a.dataset.lang); } catch (e) { /* sem armazenamento: segue sem lembrar */ }
      a.href = a.href.split('#')[0] + location.hash;
    });
  });

  // Menu do celular.
  var nav = $('#nav'), burger = $('.burger');
  function menu(open) {
    nav.classList.toggle('open', open);
    burger.setAttribute('aria-expanded', open);
  }
  if (burger) {
    burger.addEventListener('click', function () { menu(!nav.classList.contains('open')); });
    document.addEventListener('click', function (e) {
      if (nav.classList.contains('open') && !nav.contains(e.target) && e.target !== burger) menu(false);
    });
  }

  // Sumário: fechado no celular, e marca onde a leitura está.
  var toc = $('.toc');
  if (toc) {
    if (matchMedia('(max-width:1240px)').matches) toc.open = false;
    var links = {};
    all('a', toc).forEach(function (a) { links[a.hash.slice(1)] = a; });
    var spots = Object.keys(links).map(function (id) { return document.getElementById(id); }).filter(Boolean);
    var now = null, wait = false;
    var mark = function () {
      wait = false;
      var best = spots[0];
      spots.forEach(function (s) { if (s.getBoundingClientRect().top < 130) best = s; });
      if (best && links[best.id] !== now) {
        if (now) now.classList.remove('on');
        now = links[best.id];
        now.classList.add('on');
        if (toc.scrollHeight > toc.clientHeight) {
          var y = now.offsetTop - toc.offsetTop;
          if (y < toc.scrollTop + 40 || y > toc.scrollTop + toc.clientHeight - 60) toc.scrollTop = y - toc.clientHeight / 2;
        }
      }
    };
    addEventListener('scroll', function () { if (!wait) { wait = true; requestAnimationFrame(mark); } }, { passive: true });
    mark();
  }

  // Um endereço que aponta para uma pergunta fechada abre a pergunta.
  function reveal() {
    var target = location.hash.length > 1 && document.getElementById(decodeURIComponent(location.hash.slice(1)));
    if (target && target.tagName === 'DETAILS') target.open = true;
  }
  addEventListener('hashchange', reveal);
  reveal();

  // Câmara Estelar, camada por camada.
  all('.viewer').forEach(function (v) {
    all('button', v).forEach(function (b) {
      b.addEventListener('click', function () {
        v.dataset.on = b.dataset.layer;
        all('button', v).forEach(function (x) { x.setAttribute('aria-pressed', x === b); });
        all('.stage img', v).forEach(function (i) { i.hidden = i.dataset.layer !== b.dataset.layer; });
        all('.counts li', v).forEach(function (l) { l.classList.toggle('on', l.dataset.layer === b.dataset.layer); });
      });
    });
  });

  // Filtro da página de itens.
  var filter = $('#filter');
  if (filter) {
    var cells = all('[data-n]'), groups = all('[data-group]'), out = $('#count'), nothing = $('#nothing');
    var run = function () {
      var words = plain(filter.value).split(/\s+/).filter(Boolean), n = 0;
      cells.forEach(function (c) {
        var ok = words.every(function (w) { return c.dataset.n.indexOf(w) >= 0; });
        c.hidden = !ok;
        n += ok;
      });
      groups.forEach(function (g) { g.hidden = !$('[data-n]:not([hidden])', g); });
      out.textContent = n + ' ' + out.dataset.word;
      nothing.hidden = n > 0;
    };
    filter.addEventListener('input', run);
    if (filter.value) run();
  }

  // Busca no site todo. A lista só é baixada quando alguém abre a busca.
  var box = $('#search'), field = $('#q'), list = $('#results'), none = $('#none'), index = null, chosen = -1;
  if (!box || !box.showModal) return;
  function load() {
    if (index || $('#wikidata')) return;
    var s = document.createElement('script');
    s.id = 'wikidata';
    s.src = root + 'assets/search-' + lang + '.js';
    s.onload = function () {
      index = window.WIKI.map(function (e) { return { e: e, t: plain(e[0]), x: plain(e[0] + ' ' + e[2] + ' ' + e[3] + ' ' + e[4]) }; });
      find();
    };
    document.head.appendChild(s);
  }
  function choose(n) {
    var rows = list.children;
    if (!rows.length) return;
    if (rows[chosen]) rows[chosen].setAttribute('aria-selected', 'false');
    chosen = (n + rows.length) % rows.length;
    rows[chosen].setAttribute('aria-selected', 'true');
    rows[chosen].scrollIntoView({ block: 'nearest' });
    field.setAttribute('aria-activedescendant', rows[chosen].id);
  }
  function find() {
    var q = plain(field.value.trim()), words = q.split(/\s+/).filter(Boolean);
    list.textContent = '';
    chosen = -1;
    if (!index || !words.length) { none.hidden = true; field.setAttribute('aria-expanded', 'false'); return; }
    var hits = [];
    index.forEach(function (o, k) {
      if (!words.every(function (w) { return o.x.indexOf(w) >= 0; })) return;
      var score = o.t === q ? 100 : o.t.indexOf(q) === 0 ? 60 : o.t.indexOf(q) > 0 ? 40 : words.every(function (w) { return o.t.indexOf(w) >= 0; }) ? 30 : 0;
      hits.push([score - k / 1e5 + (o.e[1].indexOf('items/') === 0 ? 5 : 0), o.e]);
    });
    hits.sort(function (a, b) { return b[0] - a[0]; });
    hits.slice(0, 30).forEach(function (h, n) {
      var e = h[1], li = document.createElement('li'), a = document.createElement('a'), pic, text = document.createElement('span'), small = document.createElement('small');
      li.id = 'r' + n; li.setAttribute('role', 'option'); li.setAttribute('aria-selected', 'false');
      if (e[1].indexOf('items/') === 0) {
        pic = document.createElement('img'); pic.alt = ''; pic.src = root + 'assets/icons/' + e[4] + '.png';
      } else {
        pic = document.createElement('span'); pic.className = 'dot';
      }
      text.textContent = e[0];
      small.textContent = e[2] + (e[3] ? ': ' + e[3] : '');
      text.appendChild(small);
      a.href = here + e[1];
      a.appendChild(pic); a.appendChild(text); li.appendChild(a); list.appendChild(li);
    });
    none.hidden = hits.length > 0;
    field.setAttribute('aria-expanded', hits.length > 0);
    if (hits.length) choose(0);
  }
  function open() { load(); menu(false); box.showModal(); field.focus(); field.select(); }
  $('[data-open-search]').addEventListener('click', open);
  addEventListener('keydown', function (e) {
    var typing = /^(INPUT|TEXTAREA|SELECT)$/.test(e.target.tagName);
    if ((e.key === '/' && !typing && !e.ctrlKey && !e.metaKey) || ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k')) { e.preventDefault(); if (!box.open) open(); }
    if (e.key === 'Escape' && nav.classList.contains('open')) { menu(false); burger.focus(); }
  });
  field.addEventListener('input', find);
  field.addEventListener('keydown', function (e) {
    if (e.key === 'ArrowDown') { e.preventDefault(); choose(chosen + 1); }
    if (e.key === 'ArrowUp') { e.preventDefault(); choose(chosen - 1); }
    if (e.key === 'Escape') { e.preventDefault(); box.close(); }
    if (e.key === 'Enter') { e.preventDefault(); if (list.children[chosen]) list.children[chosen].firstChild.click(); }
  });
  list.addEventListener('click', function (e) { if (e.target.closest('a')) box.close(); });
  box.addEventListener('click', function (e) { if (e.target === box) box.close(); });
})();
