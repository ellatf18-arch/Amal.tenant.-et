(() => {
  "use strict";

  const API_BASE = String(window.AMAL_API_BASE || "https://api.amal.et").replace(/\/$/, "");
  const TOKEN_KEY = "amal_owner_access_token";
  const WORKSPACE_KEY = "amal_owner_business_workspace";
  const $ = (id) => document.getElementById(id);
  let accessToken = sessionStorage.getItem(TOKEN_KEY) || "";
  let currentBusiness = null;
  let selectedBusinessId = sessionStorage.getItem(WORKSPACE_KEY) || "";
  let workspaces = [];
  let categories = [];
  let products = [];
  let qrObjectUrl = "";
  let editingProductId = "";

  function notify(message, isError = false) {
    const notice = $("notice");
    notice.textContent = message || "";
    notice.classList.toggle("error", isError);
  }

  function showAuth() {
    $("auth-panel").classList.remove("hidden");
    $("dashboard").classList.add("hidden");
  }

  function showDashboard() {
    $("auth-panel").classList.add("hidden");
    $("dashboard").classList.remove("hidden");
  }

  function clearQrPreview() {
    if (qrObjectUrl) URL.revokeObjectURL(qrObjectUrl);
    qrObjectUrl = "";
    $("qr-image").removeAttribute("src");
    $("qr-image").classList.add("hidden");
    $("qr-download").removeAttribute("href");
    $("qr-download").classList.add("hidden");
    $("qr-placeholder").classList.remove("hidden");
    $("public-url").textContent = "";
    $("public-url").removeAttribute("href");
  }

  function clearSession() {
    accessToken = "";
    sessionStorage.removeItem(TOKEN_KEY);
    currentBusiness = null;
    selectedBusinessId = "";
    workspaces = [];
    sessionStorage.removeItem(WORKSPACE_KEY);
    categories = [];
    products = [];
    clearQrPreview();
    showAuth();
  }

  async function request(path, options = {}, responseType = "json") {
    const route = path.startsWith("/api/v1/") ? path : `/api/v1${path.startsWith("/") ? path : `/${path}`}`;
    const headers = new Headers(options.headers || {});
    headers.set("Accept", responseType === "blob" ? "image/svg+xml" : "application/json");
    if (accessToken) headers.set("Authorization", `Bearer ${accessToken}`);
    if (accessToken && selectedBusinessId) headers.set("X-AMAL-BUSINESS-ID", selectedBusinessId);

    let body = options.body;
    if (body !== undefined && !(body instanceof FormData) && typeof body !== "string") {
      headers.set("Content-Type", "application/json");
      body = JSON.stringify(body);
    }

    const response = await fetch(`${API_BASE}${route}`, {
      ...options,
      body,
      headers,
      cache: "no-store",
      credentials: "omit",
    });

    if (responseType === "blob") {
      if (!response.ok) {
        const message = await response.text();
        throw new Error(message || `Request failed (${response.status})`);
      }
      return response.blob();
    }

    const contentType = response.headers.get("content-type") || "";
    const data = contentType.includes("application/json") ? await response.json() : null;
    if (!response.ok) {
      if (response.status === 401) {
        clearSession();
        throw new Error("Your session expired. Please sign in again.");
      }
      throw new Error(data?.message || data?.error?.message || `Request failed (${response.status})`);
    }
    return data;
  }

  function saveSession(data) {
    if (!data?.accessToken) throw new Error("The API did not return an access token.");
    accessToken = data.accessToken;
    sessionStorage.setItem(TOKEN_KEY, accessToken);
    if (data.business?.id) {
      selectedBusinessId = data.business.id;
      sessionStorage.setItem(WORKSPACE_KEY, selectedBusinessId);
    }
  }

  function moneyFromCents(value) {
    const amount = Number(value || 0) / 100;
    return new Intl.NumberFormat("en-ET", {
      style: "currency",
      currency: "ETB",
      maximumFractionDigits: 2,
    }).format(amount);
  }

  function resetProductForm() {
    editingProductId = "";
    $("product-form").reset();
    $("product-submit").textContent = "Add product";
  }

  function renderCategories() {
    const list = $("category-list");
    const select = $("product-category");
    list.replaceChildren();
    select.replaceChildren();

    if (!categories.length) {
      const empty = document.createElement("li");
      empty.className = "muted";
      empty.textContent = "Add a category before creating products.";
      list.append(empty);
      select.add(new Option("No categories yet", ""));
      $("product-form").querySelector("button[type=submit]").disabled = true;
      return;
    }

    $("product-form").querySelector("button[type=submit]").disabled = false;
    for (const category of categories) {
      select.add(new Option(category.name_en, category.id));
      const item = document.createElement("li");
      const copy = document.createElement("div");
      copy.className = "item-copy";
      const name = document.createElement("strong");
      name.textContent = category.name_en;
      const translations = document.createElement("small");
      translations.textContent = [category.name_am, category.name_om].filter(Boolean).join(" · ");
      copy.append(name, translations);

      const remove = document.createElement("button");
      remove.type = "button";
      remove.className = "button secondary";
      remove.textContent = "Remove";
      remove.addEventListener("click", async () => {
        if (!window.confirm(`Remove category “${category.name_en}”? Products in it will no longer appear in the public menu.`)) return;
        try {
          await request(`/businesses/me/categories/${encodeURIComponent(category.id)}`, { method: "DELETE" });
          notify("Category removed.");
          await loadDashboard();
        } catch (error) {
          notify(error.message, true);
        }
      });
      item.append(copy, remove);
      list.append(item);
    }
  }

  function renderProducts() {
    const list = $("product-list");
    list.replaceChildren();
    if (!products.length) {
      const empty = document.createElement("li");
      empty.className = "muted";
      empty.textContent = "No products yet. Add your first menu item.";
      list.append(empty);
      return;
    }

    for (const product of products) {
      const item = document.createElement("li");
      const copy = document.createElement("div");
      copy.className = "item-copy";
      const name = document.createElement("strong");
      name.textContent = product.name_en;
      const detail = document.createElement("small");
      detail.textContent = `${moneyFromCents(product.price_etb_cents)} · ${product.category_name_en || "Menu"} · ${product.is_available ? "Available" : "Unavailable"}`;
      copy.append(name, detail);

      const actions = document.createElement("div");
      actions.className = "item-actions";
      const edit = document.createElement("button");
      edit.type = "button";
      edit.className = "button secondary";
      edit.textContent = "Edit";
      edit.addEventListener("click", () => {
        editingProductId = product.id;
        $("product-category").value = product.category_id;
        $("product-name-en").value = product.name_en || "";
        $("product-name-am").value = product.name_am || "";
        $("product-name-om").value = product.name_om || "";
        $("product-description").value = product.description_en || "";
        $("product-price").value = (Number(product.price_etb_cents || 0) / 100).toFixed(2);
        $("product-dietary").value = product.dietary_tag || "NONE";
        $("product-available").value = String(product.is_available !== false);
        $("product-submit").textContent = "Save product changes";
        $("product-name-en").focus();
      });

      const remove = document.createElement("button");
      remove.type = "button";
      remove.className = "button secondary";
      remove.textContent = "Remove";
      remove.addEventListener("click", async () => {
        if (!window.confirm(`Remove “${product.name_en}” from your menu?`)) return;
        try {
          await request(`/businesses/me/products/${encodeURIComponent(product.id)}`, { method: "DELETE" });
          if (editingProductId === product.id) resetProductForm();
          notify("Product removed.");
          await loadDashboard();
        } catch (error) {
          notify(error.message, true);
        }
      });

      actions.append(edit, remove);
      item.append(copy, actions);
      list.append(item);
    }
  }

  async function loadWorkspaces() {
    const result = await request("/businesses/me/workspaces");
    workspaces = Array.isArray(result?.workspaces) ? result.workspaces : [];
    if (!workspaces.some((workspace) => workspace.businessId === selectedBusinessId)) {
      selectedBusinessId = workspaces.length === 1 ? workspaces[0].businessId : "";
    }
    if (selectedBusinessId) sessionStorage.setItem(WORKSPACE_KEY, selectedBusinessId);
    else sessionStorage.removeItem(WORKSPACE_KEY);

    const selector = $("workspace-select");
    selector.replaceChildren();
    selector.add(new Option("Choose a business", ""));
    for (const workspace of workspaces) {
      selector.add(new Option(workspace.name + " · " + workspace.city, workspace.businessId));
    }
    selector.value = selectedBusinessId;
    selector.classList.toggle("hidden", workspaces.length < 2);
  }

  async function loadDashboard() {
    if (!workspaces.length) await loadWorkspaces();
    const workspaceContent = $("workspace-content");
    const pickerHelp = $("workspace-picker-help");
    if (!selectedBusinessId) {
      currentBusiness = null;
      categories = [];
      products = [];
      $("business-name-display").textContent = workspaces.length
        ? "Choose a business workspace"
        : "No active business workspace";
      $("business-meta").textContent = "";
      pickerHelp.textContent = workspaces.length
        ? "Select one of your businesses above to manage its menu. Your access is verified separately for each workspace."
        : "Your account does not currently have an active business membership. Contact your business administrator.";
      pickerHelp.classList.remove("hidden");
      workspaceContent.classList.add("hidden");
      showDashboard();
      return;
    }

    pickerHelp.classList.add("hidden");
    workspaceContent.classList.remove("hidden");
    const [profile, categoryResult, productResult] = await Promise.all([
      request("/businesses/me/profile"),
      request("/businesses/me/categories"),
      request("/businesses/me/products"),
    ]);
    currentBusiness = profile.business;
    categories = categoryResult.categories || [];
    products = productResult.products || [];

    $("profile-name").value = currentBusiness.name || "";
    $("profile-tagline-en").value = currentBusiness.tagline_en || "";
    $("profile-tagline-am").value = currentBusiness.tagline_am || "";
    $("profile-tagline-om").value = currentBusiness.tagline_om || "";
    $("profile-address").value = currentBusiness.address || "";
    $("profile-phone").value = currentBusiness.phone || "";
    $("profile-hours").value = currentBusiness.opening_hours || "";
    $("profile-open").value = String(currentBusiness.is_open !== false);
    $("profile-whatsapp").value = currentBusiness.whatsapp_handle || "";
    $("profile-telegram").value = currentBusiness.telegram_handle || "";
    $("profile-telebirr").value = currentBusiness.direct_telebirr_number || "";
    $("profile-cbe-birr").value = currentBusiness.direct_cbe_birr_number || "";
    $("profile-cbe-account").value = currentBusiness.direct_cbe_account || "";

    $("business-name-display").textContent = currentBusiness.name || "Your business";
    $("business-meta").textContent = [
      currentBusiness.city,
      currentBusiness.address,
      currentBusiness.phone,
    ].filter(Boolean).join(" · ");
    $("publish-status").textContent = currentBusiness.is_published
      ? "Your menu is published and available to customers."
      : "Not published yet. Add at least one category and one available product.";
    $("publish-button").disabled = currentBusiness.is_published;
    $("publish-button").textContent = currentBusiness.is_published ? "Menu published" : "Publish menu";
    $("load-qr-button").classList.toggle("hidden", !currentBusiness.is_published);
    renderCategories();
    renderProducts();
    showDashboard();
  }

  async function loadQr() {
    if (!currentBusiness?.is_published) {
      notify("Publish your menu before generating its QR code.", true);
      return;
    }
    try {
      const result = await request("/businesses/me/qr");
      const blob = await request(result.qr.svgUrl, {}, "blob");
      if (qrObjectUrl) URL.revokeObjectURL(qrObjectUrl);
      qrObjectUrl = URL.createObjectURL(blob);
      $("qr-image").src = qrObjectUrl;
      $("qr-image").classList.remove("hidden");
      $("qr-placeholder").classList.add("hidden");
      $("qr-download").href = qrObjectUrl;
      $("qr-download").classList.remove("hidden");
      $("public-url").href = result.qr.public_url;
      $("public-url").textContent = result.qr.public_url;
      notify("Your menu QR code is ready.");
    } catch (error) {
      notify(error.message, true);
    }
  }

  $("login-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    notify("Signing in…");
    const payload = {
      email: $("login-email").value.trim(),
      password: $("login-password").value,
    };
    try {
      const result = await request("/auth/login", { method: "POST", body: payload });
      saveSession(result);
      await loadWorkspaces();
      await loadDashboard();
      notify("Signed in.");
    } catch (error) {
      notify(error.message, true);
    }
  });

  $("register-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    notify("Creating your account and business…");
    const payload = {
      email: $("register-email").value.trim(),
      password: $("register-password").value,
      fullName: $("full-name").value.trim(),
      createNewBusiness: true,
      businessName: $("business-name").value.trim(),
      categoryCode: $("category-code").value,
      businessAddress: $("business-address").value.trim(),
      city: $("business-city").value.trim(),
      phone: $("business-phone").value.trim(),
    };
    try {
      const result = await request("/auth/register", { method: "POST", body: payload });
      saveSession(result);
      await loadWorkspaces();
      await loadDashboard();
      notify("Business created. Add categories and products to build your menu.");
    } catch (error) {
      notify(error.message, true);
    }
  });

  $("profile-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    const payload = {
      name: $("profile-name").value.trim(),
      taglineEn: $("profile-tagline-en").value.trim(),
      taglineAm: $("profile-tagline-am").value.trim(),
      taglineOm: $("profile-tagline-om").value.trim(),
      address: $("profile-address").value.trim(),
      phone: $("profile-phone").value.trim(),
      openingHours: $("profile-hours").value.trim(),
      isOpen: $("profile-open").value === "true",
      whatsappHandle: $("profile-whatsapp").value.trim() || null,
      telegramHandle: $("profile-telegram").value.trim() || null,
      directTelebirrNumber: $("profile-telebirr").value.trim() || null,
      directCbeBirrNumber: $("profile-cbe-birr").value.trim() || null,
      directCbeAccount: $("profile-cbe-account").value.trim() || null,
    };
    try {
      await request("/businesses/me/profile", { method: "PATCH", body: payload });
      await loadDashboard();
      notify("Business profile saved.");
    } catch (error) {
      notify(error.message, true);
    }
  });

  $("category-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    try {
      await request("/businesses/me/categories", {
        method: "POST",
        body: {
          nameEn: $("category-name-en").value.trim(),
          nameAm: $("category-name-am").value.trim(),
          nameOm: $("category-name-om").value.trim(),
        },
      });
      $("category-form").reset();
      notify("Category added.");
      await loadDashboard();
    } catch (error) {
      notify(error.message, true);
    }
  });

  $("product-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    const price = Number($("product-price").value);
    if (!Number.isFinite(price) || price <= 0) {
      notify("Enter a valid product price in ETB.", true);
      return;
    }
    const payload = {
      categoryId: $("product-category").value,
      nameEn: $("product-name-en").value.trim(),
      nameAm: $("product-name-am").value.trim(),
      nameOm: $("product-name-om").value.trim(),
      descriptionEn: $("product-description").value.trim(),
      priceEtbCents: Math.round(price * 100),
      dietaryTag: $("product-dietary").value,
      isAvailable: $("product-available").value === "true",
    };
    try {
      if (editingProductId) {
        await request(`/businesses/me/products/${encodeURIComponent(editingProductId)}`, {
          method: "PATCH",
          body: payload,
        });
        notify("Product updated.");
      } else {
        await request("/businesses/me/products", { method: "POST", body: payload });
        notify("Product added.");
      }
      resetProductForm();
      await loadDashboard();
    } catch (error) {
      notify(error.message, true);
    }
  });

  $("workspace-select").addEventListener("change", async () => {
    clearQrPreview();
    selectedBusinessId = $("workspace-select").value;
    if (selectedBusinessId) sessionStorage.setItem(WORKSPACE_KEY, selectedBusinessId);
    else sessionStorage.removeItem(WORKSPACE_KEY);
    resetProductForm();
    try {
      await loadDashboard();
      if (selectedBusinessId) notify("Business workspace switched.");
    } catch (error) {
      notify(error.message, true);
    }
  });

  $("load-qr-button").addEventListener("click", loadQr);

  $("publish-button").addEventListener("click", async () => {
    try {
      await request("/businesses/me/publish", { method: "POST" });
      await loadDashboard();
      await loadQr();
    } catch (error) {
      notify(error.message, true);
    }
  });

  $("logout-button").addEventListener("click", async () => {
    try {
      if (accessToken) await request("/auth/logout", { method: "POST" });
    } catch {
      // Local sign-out still clears the short-lived bearer token.
    }
    clearSession();
    notify("Signed out.");
  });

  if (accessToken) {
    loadWorkspaces().then(loadDashboard).then(() => notify("Welcome back.")).catch((error) => {
      clearSession();
      notify(error.message, true);
    });
  } else {
    showAuth();
  }
})();
