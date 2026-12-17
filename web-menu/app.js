// AMAL 2027 Public Mobile-Web Menu Client (Public DTO only: zero private analytics/PII)
const UI_COPY = {
  EN: { open: "Open", closed: "Closed", search: "Search menu...", all: "All", allFoods: "All Foods", fasting: "Fasting (ጾም)", nonFasting: "Non-fasting", soldOut: "Sold out", emptyTitle: "No matching menu items", clear: "Clear filters", call: "Call", lowDataOn: "Low-Data: ON", lowDataOff: "Low-Data: OFF", payTitle: "Direct Business Payment Info", payNote: "Pay this business directly. AMAL does not process customer payments.", hours: "Hours" },
  AM: { open: "ክፍት ነው", closed: "ዝግ ነው", search: "ምርቶችን ይፈልጉ...", all: "ሁሉም", allFoods: "ሁሉም ምግቦች", fasting: "ጾም", nonFasting: "ፍስግ", soldOut: "አልቋል", emptyTitle: "ምንም ተዛማጅ ምርት አልተገኘም", clear: "ማጣሪያ አጽዳ", call: "ይደውሉ", lowDataOn: "ዝቅተኛ ዳታ፡ በርቷል", lowDataOff: "ዝቅተኛ ዳታ፡ ጠፍቷል", payTitle: "ቀጥታ የንግድ ክፍያ መረጃ", payNote: "ለንግዱ በቀጥታ ይክፈሉ። አመል የደንበኞችን ክፍያ አያስተላልፍም።", hours: "የሥራ ሰዓት" },
  OM: { open: "Banaadha", closed: "Cufaamtu", search: "Meenuu keessaa barbaadi...", all: "Hunda", allFoods: "Nyaata Hunda", fasting: "Sooma", nonFasting: "Fissig", soldOut: "Dhumateera", emptyTitle: "Meenuun wal-fakkaatu hin argamne", clear: "Calaltuu haqi", call: "Bilbili", lowDataOn: "Daataa Xiqqaa: BANA", lowDataOff: "Daataa Xiqqaa: CUFA", payTitle: "Odeeffannoo Kaffaltii Kallattii", payNote: "Daldalaaf kallattiin kaffalaa. AMAL kaffaltii maamilaa hin qopheessu.", hours: "Sa’aatii hojii" }
};

// Static fallback sample strictly labeled DEMO until connected to /api/v1/public/m/<slug>
const DEMO_STOREFRONT = {
  slug: "kebena-coffee",
  name: "Kebena Coffee House (Demo)",
  tagline: { EN: "Single-origin Jimma roasts & pastries", AM: "የጅማ ልዩ ቡና እና ትኩስ ሳምቡሳ", OM: "Buna Jimmaa qulqulluu fi saambuusaa" },
  address: "Kochi Road, Jimma, Ethiopia · 06:30 – 21:00",
  isOpen: true,
  phone: "+251470001122",
  whatsapp: "251470001122",
  directPayments: [
    { provider: "Telebirr (Example)", value: "Configure in Business Profile" },
    { provider: "CBE Birr (Example)", value: "Configure in Business Profile" }
  ],
  items: [
    { id: "1", category: { EN: "Coffee & Tea", AM: "ቡና እና ሻይ", OM: "Buna fi Shaayii" }, name: { EN: "Macchiato", AM: "ማኪያቶ", OM: "Maakiyaatoo" }, desc: { EN: "Jimma espresso with steamed milk.", AM: "የጅማ ኤስፕሬሶ ከትኩስ ወተት ጋር።", OM: "Buna Jimmaa aannan ho'aa waliin." }, priceEtb: 55, dietary: "NON_FASTING", available: true },
    { id: "2", category: { EN: "Coffee & Tea", AM: "ቡና እና ሻይ", OM: "Buna fi Shaayii" }, name: { EN: "Buna with Spice", AM: "ቅመም ቡና", OM: "Buna Mi'eessituu" }, desc: { EN: "Traditional roasted buna with rue & cardamom.", AM: "በጤናዳም እና ኮረሪማ የተቀመመ ቡና።", OM: "Buna aadaa koorarimaa fi cilaaddamaan." }, priceEtb: 35, dietary: "FASTING", available: true },
    { id: "3", category: { EN: "Snacks", AM: "መክሰስ", OM: "Nyaata Salphaa" }, name: { EN: "Lentil Sambusa", AM: "የምስር ሳምቡሳ", OM: "Saambuusaa Misiraa" }, desc: { EN: "Crisp pastry with spiced red lentils.", AM: "በቅመም የተሰራ የምስር ሳምቡሳ።", OM: "Saambuusaa misira mi'eessituudhaan." }, priceEtb: 25, dietary: "FASTING", available: true }
  ]
};

let state = { lang: "EN", category: "ALL", dietary: "ALL", query: "", lowData: false, storefront: DEMO_STOREFRONT, loadError: "" };

function slugFromLocation() {
  const parts = window.location.pathname.split("/").filter(Boolean);
  const mIndex = parts.indexOf("m");
  if (mIndex >= 0 && parts[mIndex + 1]) return parts[mIndex + 1];
  const params = new URLSearchParams(window.location.search);
  return params.get("slug") || "kebena-coffee";
}

function escapeHtml(value) {
  return String(value ?? "").replace(/[&<>"']/g, char => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
  })[char]);
}

function safeImageUrl(value) {
  if (!value) return "";
  try {
    const url = new URL(String(value), window.location.origin);
    const sameOrigin = url.origin === window.location.origin;
    if (url.protocol !== "https:" && !(sameOrigin && url.protocol === window.location.protocol)) return "";
    return url.href;
  } catch {
    return "";
  }
}

function localized(value, lang) {
  const text = String(value ?? "");
  return { [lang]: text, EN: text };
}

function normalizeApiStorefront(payload, lang) {
  const source = payload && payload.storefront;
  if (!payload || payload.success !== true || !source || !Array.isArray(source.categories) || !Array.isArray(source.products)) {
    throw new Error("The menu service returned an unsupported response.");
  }

  const categories = new Map(source.categories.map(category => [
    category.id,
    category.name
  ]));
  const direct = source.directPayment || {};
  const directPayments = [
    ["Telebirr", direct.telebirr],
    ["CBE Birr", direct.cbeBirr],
    ["CBE Account", direct.cbeAccount]
  ].filter(([, value]) => value).map(([provider, value]) => ({ provider, value }));

  return {
    slug: source.slug,
    name: source.name,
    tagline: localized(source.tagline, lang),
    address: [source.location?.address, source.location?.city, source.location?.region, source.location?.country]
      .filter(Boolean).join(", "),
    openingHours: source.operations?.openingHours || "",
    isOpen: source.operations?.isOpen === true,
    phone: source.contact?.phone || "",
    whatsapp: String(source.contact?.whatsapp || "").replace(/[^0-9]/g, ""),
    directPayments,
    items: source.products.map(product => ({
      id: product.id,
      category: localized(categories.get(product.categoryId) || "", lang),
      name: localized(product.name, lang),
      desc: localized(product.description, lang),
      priceEtb: Number(product.priceEtb),
      dietary: product.dietaryTag || "NON_FASTING",
      imageUrl: product.imageUrl || "",
      available: true
    }))
  };
}

async function loadStorefront() {
  const slug = slugFromLocation();
  document.getElementById("canonical-url").textContent = `https://amal.et/m/${slug}`;
  const apiBase = String(window.AMAL_API_BASE || "").replace(/\/$/, "");
  if (apiBase) {
    try {
      const res = await fetch(`${apiBase}/api/v1/public/m/${encodeURIComponent(slug)}?lang=${state.lang}`, {
        headers: { accept: "application/json" }
      });
      if (!res.ok) throw new Error(`Menu unavailable (HTTP ${res.status}).`);
      state.storefront = normalizeApiStorefront(await res.json(), state.lang);
    } catch (error) {
      state.storefront = null;
      state.loadError = error instanceof Error ? error.message : "The menu could not be loaded.";
    }
  } else if (slug !== DEMO_STOREFRONT.slug) {
    state.storefront = null;
    state.loadError = "The live menu service is not configured.";
  } else {
    state.storefront = DEMO_STOREFRONT;
    state.loadError = "";
  }
  render();
}

function render() {
  const t = UI_COPY[state.lang];
  const s = state.storefront;
  const badge = document.getElementById("status-badge");
  const demoBadge = document.querySelector(".pill.demo");
  if (demoBadge) demoBadge.classList.toggle("hidden", s !== DEMO_STOREFRONT);
  if (!s) {
    badge.textContent = "Unavailable";
    badge.className = "pill closed";
    document.getElementById("venue-name").textContent = "Menu unavailable";
    document.getElementById("venue-tagline").textContent = state.loadError || "Please try again later.";
    document.getElementById("venue-address").textContent = "";
    document.getElementById("call-link").classList.add("hidden");
    document.getElementById("wa-link").classList.add("hidden");
    document.getElementById("category-chips").innerHTML = "";
    document.getElementById("dietary-chips").innerHTML = "";
    document.getElementById("menu-list").innerHTML = `<div class="empty-box"><p>${escapeHtml(state.loadError || "Menu unavailable")}</p></div>`;
    document.getElementById("direct-pay-card").classList.add("hidden");
    return;
  }
  document.getElementById("call-link").classList.toggle("hidden", !s.phone);
  document.getElementById("wa-link").classList.toggle("hidden", !s.whatsapp);
  badge.textContent = s.isOpen ? t.open : t.closed;
  badge.className = `pill ${s.isOpen ? "open" : "closed"}`;
  document.title = `${s.name} — AMAL Digital Menu`;
  document.getElementById("venue-name").textContent = s.name;
  document.getElementById("venue-tagline").textContent = s.tagline[state.lang] || s.tagline.EN;
  document.getElementById("venue-address").textContent = [
    s.address,
    s.openingHours ? `${t.hours}: ${s.openingHours}` : "",
  ].filter(Boolean).join(" · ");
  const callLink = document.getElementById("call-link");
  callLink.href = `tel:${s.phone}`;
  callLink.textContent = t.call;
  document.getElementById("wa-link").href = `https://wa.me/${s.whatsapp}`;
  document.getElementById("data-saver-btn").textContent = state.lowData ? t.lowDataOn : t.lowDataOff;
  document.getElementById("search-input").placeholder = t.search;

  const cats = ["ALL", ...new Set(s.items.map(i => i.category[state.lang] || i.category.EN))];
  document.getElementById("category-chips").innerHTML = cats.map(c =>
    `<button type="button" class="chip ${state.category === c ? "active" : ""}" data-cat="${escapeHtml(c)}">${escapeHtml(c === "ALL" ? t.all : c)}</button>`
  ).join("");

  const diets = [["ALL", t.allFoods], ["FASTING", t.fasting], ["NON_FASTING", t.nonFasting]];
  document.getElementById("dietary-chips").innerHTML = diets.map(([id, lbl]) =>
    `<button type="button" class="chip ${state.dietary === id ? "active" : ""}" data-diet="${id}">${lbl}</button>`
  ).join("");

  const filtered = s.items.filter(i => {
    const catName = i.category[state.lang] || i.category.EN;
    const okCat = state.category === "ALL" || catName === state.category;
    const okDiet = state.dietary === "ALL" || i.dietary === state.dietary;
    const q = state.query.trim().toLowerCase();
    const okQ = !q || (i.name[state.lang] || i.name.EN).toLowerCase().includes(q) || (i.desc[state.lang] || i.desc.EN).toLowerCase().includes(q);
    return okCat && okDiet && okQ;
  });

  const listEl = document.getElementById("menu-list");
  if (filtered.length === 0) {
    listEl.innerHTML = `<div class="empty-box"><p>${t.emptyTitle}</p><button id="reset-btn" class="btn primary" type="button">${t.clear}</button></div>`;
    document.getElementById("reset-btn").onclick = () => { state.category = "ALL"; state.dietary = "ALL"; state.query = ""; document.getElementById("search-input").value = ""; render(); };
  } else {
    listEl.innerHTML = filtered.map(i => {
      const priceFmt = `ETB ${Number(i.priceEtb).toLocaleString("en-US")}`;
      const soldTag = !i.available ? `<span class="tag soldout">${t.soldOut}</span>` : "";
      const dietTag = i.dietary === "FASTING" ? `<span class="tag">${t.fasting}</span>` : "";
      const imageUrl = state.lowData ? "" : safeImageUrl(i.imageUrl);
      const imageMarkup = imageUrl
        ? `<img class="menu-card-image" src="${escapeHtml(imageUrl)}" alt="${escapeHtml(i.name[state.lang] || i.name.EN)}" loading="lazy" decoding="async">`
        : "";
      return `<article class="menu-card"><div>${imageMarkup}<h3>${escapeHtml(i.name[state.lang] || i.name.EN)}</h3><p>${escapeHtml(i.desc[state.lang] || i.desc.EN)}</p>${soldTag}${dietTag}</div><div class="price">${escapeHtml(priceFmt)}</div></article>`;
    }).join("");
  }

  const payCard = document.getElementById("direct-pay-card");
  if (s.directPayments && s.directPayments.length) {
    payCard.classList.remove("hidden");
    document.getElementById("direct-pay-title").textContent = t.payTitle;
    document.getElementById("direct-pay-note").textContent = t.payNote;
    document.getElementById("direct-pay-list").innerHTML = s.directPayments.map(p => `<li><strong>${escapeHtml(p.provider)}:</strong> ${escapeHtml(p.value)}</li>`).join("");
  } else {
    payCard.classList.add("hidden");
  }

  document.querySelectorAll("[data-cat]").forEach(b => b.onclick = () => { state.category = b.dataset.cat; render(); });
  document.querySelectorAll("[data-diet]").forEach(b => b.onclick = () => { state.dietary = b.dataset.diet; render(); });
}

document.querySelectorAll(".lang-switch button").forEach(btn => {
  btn.onclick = () => {
    document.querySelectorAll(".lang-switch button").forEach(x => x.classList.remove("active"));
    btn.classList.add("active");
    state.lang = btn.dataset.lang;
    state.category = "ALL";
    loadStorefront();
  };
});
document.getElementById("search-input").oninput = e => { state.query = e.target.value; render(); };
document.getElementById("data-saver-btn").onclick = () => { state.lowData = !state.lowData; render(); };
loadStorefront();
