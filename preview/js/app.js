(function () {
  const THEME_KEY = "dbbridge-preview-theme";
  const NAV_PRIMARY = [
    { id: "overview", label: "Overview", icon: "dashboard" },
    { id: "connections", label: "Connections", icon: "database" },
    { id: "migrations", label: "Migrations", icon: "swap" },
    { id: "settings", label: "Settings", icon: "settings" },
  ];
  const NAV_PLANNED = [
    { id: "schema", label: "Schema Explorer", icon: "searchCode" },
    { id: "history", label: "Migration History", icon: "history" },
    { id: "reports", label: "Reports", icon: "chart" },
    { id: "connectors", label: "Connectors", icon: "plug" },
  ];

  const ALL_IDS = NAV_PRIMARY.concat(NAV_PLANNED).map((n) => n.id);
  const state = {
    page: readHashPage(),
    theme: readInitialTheme(),
    connMode: "structured",
    wizardStep: 1,
    selectedEntity: "public.customers",
    connectorFilter: "ALL",
    historyFilter: "ALL",
    expandedJob: "job-1042",
  };

  function readInitialTheme() {
    const saved = window.localStorage.getItem(THEME_KEY);
    if (saved === "light" || saved === "dark") return saved;
    return "dark";
  }

  function readHashPage() {
    const raw = window.location.hash.replace(/^#\/?/, "").trim();
    return ALL_IDS.includes(raw) ? raw : "overview";
  }

  function applyTheme() {
    document.documentElement.dataset.theme = state.theme;
    const btn = document.getElementById("theme-toggle-btn");
    if (btn) {
      btn.innerHTML = `
        <span class="flex items-center gap-2">
          ${icon(state.theme === "dark" ? "moon" : "sun", 15)}
          <span>Theme</span>
        </span>
        <span class="font-medium" style="color:var(--text-primary)">${state.theme === "dark" ? "Dark" : "Light"}</span>`;
    }
  }

  function renderNavItem(item, badgeText) {
    const active = state.page === item.id ? "active" : "";
    const badge = badgeText ? `<span class="badge badge-outline" style="padding:1px 6px;font-size:10px">${badgeText}</span>` : "";
    return `
      <button class="nav-item ${active}" data-nav="${item.id}" type="button">
        <span class="nav-item-left">${icon(item.icon, 16)}<span>${item.label}</span></span>
        ${badge}
      </button>`;
  }

  function renderSidebar() {
    document.getElementById("nav-primary").innerHTML = NAV_PRIMARY.map((i) => renderNavItem(i, "")).join("");
    document.getElementById("nav-planned").innerHTML = NAV_PLANNED.map((i) => renderNavItem(i, "Target")).join("");
  }

  function renderPage() {
    const renderer = window.PREVIEW_PAGES[state.page] || window.PREVIEW_PAGES.overview;
    document.getElementById("page-root").innerHTML = renderer(state);
    renderSidebar();
    applyTheme();
  }

  function navigate(id) {
    if (!ALL_IDS.includes(id)) return;
    state.page = id;
    if (window.location.hash !== `#${id}`) {
      window.location.hash = id;
    }
    closeMobileSidebar();
    renderPage();
    window.scrollTo({ top: 0, behavior: "instant" });
  }

  function toggleTheme() {
    state.theme = state.theme === "dark" ? "light" : "dark";
    window.localStorage.setItem(THEME_KEY, state.theme);
    renderPage();
  }

  function showToast(msg) {
    const container = document.getElementById("toast-container");
    if (!container) return;
    const el = document.createElement("div");
    el.className = "toast";
    el.textContent = msg;
    container.appendChild(el);
    window.setTimeout(() => el.remove(), 3400);
  }

  function closeMobileSidebar() {
    document.getElementById("sidebar").classList.remove("open");
    document.getElementById("sidebar-backdrop").classList.remove("open");
  }

  document.addEventListener("click", (event) => {
    const navEl = event.target.closest("[data-nav]");
    if (navEl) {
      navigate(navEl.getAttribute("data-nav"));
      return;
    }

    const stateEl = event.target.closest("[data-set-state]");
    if (stateEl) {
      const raw = stateEl.getAttribute("data-set-state");
      const splitIdx = raw.indexOf(":");
      const key = raw.slice(0, splitIdx);
      const val = raw.slice(splitIdx + 1);
      state[key] = val;
      renderPage();
      return;
    }

    const toastEl = event.target.closest("[data-toast]");
    if (toastEl) {
      showToast(toastEl.getAttribute("data-toast"));
      return;
    }

    const actionEl = event.target.closest("[data-action]");
    if (actionEl) {
      const act = actionEl.getAttribute("data-action");
      if (act === "toggle-theme") toggleTheme();
      if (act === "open-sidebar") {
        document.getElementById("sidebar").classList.add("open");
        document.getElementById("sidebar-backdrop").classList.add("open");
      }
      if (act === "close-sidebar") closeMobileSidebar();
    }
  });

  window.addEventListener("hashchange", () => {
    state.page = readHashPage();
    renderPage();
  });

  document.getElementById("brand-mark").innerHTML = icon("layers", 18);
  document.getElementById("mobile-menu-icon").innerHTML = icon("menu", 16);
  renderPage();
})();
