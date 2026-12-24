const state = {
  sort: "SKU",
  ascending: true,
  search: "",
  status: "",
};

const money = (value) =>
  Number(value ?? 0).toLocaleString(undefined, { style: "currency", currency: "USD" });

async function api(path, options) {
  const response = await fetch(path, {
    headers: { "Content-Type": "application/json" },
    ...options,
  });
  const body = await response.json().catch(() => ({}));
  if (!response.ok) {
    throw new Error(body.message || "Request failed");
  }
  return body;
}

function setTheme(theme) {
  document.documentElement.setAttribute("data-theme", theme);
  localStorage.setItem("stockpilot-theme", theme);
  document.getElementById("themeToggle").textContent =
    theme === "dark" ? "Light mode" : "Dark mode";
}

async function loadDashboard() {
  const data = await api("/api/dashboard");
  const kpis = [
    ["Products", data.productCount],
    ["Inventory value", money(data.inventoryCost)],
    ["Low stock", data.lowStockCount],
    ["Out of stock", data.outOfStockCount],
  ];
  document.getElementById("kpis").innerHTML = kpis
    .map(([label, value]) => `<div class="kpi"><span>${label}</span><strong>${value}</strong></div>`)
    .join("");

  const alerts = data.alerts || [];
  document.getElementById("alertList").innerHTML = alerts.length
    ? alerts
        .map(
          (alert) => `<li>
            <strong>${alert.sku}</strong> · ${alert.type}<br />
            <span class="muted">${alert.message}</span><br />
            <button data-ack="${alert.id}" class="ghost" type="button">Acknowledge</button>
          </li>`
        )
        .join("")
    : `<li class="muted">No active alerts</li>`;

  const reorder = data.reorderSuggestions || [];
  document.getElementById("reorderList").innerHTML = reorder.length
    ? reorder
        .map(
          (item) =>
            `<li><strong>${item.sku}</strong> — order ${item.suggestedQuantity} <span class="muted">(${item.reason})</span></li>`
        )
        .join("")
    : `<li class="muted">Nothing to reorder</li>`;

  const categories = Object.entries(data.stockByCategory || {});
  const max = Math.max(1, ...categories.map(([, qty]) => qty));
  document.getElementById("categoryChart").innerHTML = categories
    .map(
      ([name, qty]) => `<div class="bar-row"><span>${name}</span><div class="bar"><span style="width:${
        (qty / max) * 100
      }%"></span></div><span>${qty}</span></div>`
    )
    .join("");
}

async function loadProducts() {
  const params = new URLSearchParams({
    search: state.search,
    sort: state.sort,
    ascending: String(state.ascending),
  });
  if (state.status) params.set("status", state.status);
  const page = await api(`/api/products?${params}`);
  document.getElementById("productRows").innerHTML = (page.items || [])
    .map(
      (product) => `<tr>
        <td>${product.sku}</td>
        <td>${product.name}</td>
        <td>${product.quantityOnHand}</td>
        <td>${product.reorderPoint}</td>
        <td>${money(product.unitPrice)}</td>
        <td><span class="badge ${product.stockStatus || statusOf(product)}">${statusOf(product)}</span></td>
        <td class="qty-actions">
          <button data-issue="${product.sku}" type="button">−</button>
          <button data-receive="${product.sku}" type="button">+</button>
        </td>
      </tr>`
    )
    .join("");
}

function statusOf(product) {
  if (product.quantityOnHand <= 0) return "OUT";
  if (product.quantityOnHand <= product.reorderPoint) return "LOW";
  return "HEALTHY";
}

async function refresh() {
  await Promise.all([loadDashboard(), loadProducts()]);
}

document.getElementById("refreshBtn").addEventListener("click", refresh);
document.getElementById("seedBtn").addEventListener("click", async () => {
  await api("/api/seed", { method: "POST" });
  await refresh();
});
document.getElementById("themeToggle").addEventListener("click", () => {
  const next = document.documentElement.getAttribute("data-theme") === "dark" ? "light" : "dark";
  setTheme(next);
});
document.getElementById("search").addEventListener("input", (event) => {
  state.search = event.target.value;
  loadProducts();
});
document.getElementById("statusFilter").addEventListener("change", (event) => {
  state.status = event.target.value;
  loadProducts();
});
document.querySelectorAll("th[data-sort]").forEach((header) => {
  header.addEventListener("click", () => {
    const sort = header.getAttribute("data-sort");
    state.ascending = state.sort === sort ? !state.ascending : true;
    state.sort = sort;
    loadProducts();
  });
});
document.body.addEventListener("click", async (event) => {
  const target = event.target;
  if (!(target instanceof HTMLElement)) return;
  try {
    if (target.dataset.ack) {
      await api(`/api/alerts/${target.dataset.ack}/ack`, { method: "POST" });
      await refresh();
    }
    if (target.dataset.receive) {
      await api(`/api/products/${target.dataset.receive}/stock`, {
        method: "POST",
        body: JSON.stringify({ action: "receive", quantity: 1, reason: "Dashboard receive" }),
      });
      await refresh();
    }
    if (target.dataset.issue) {
      await api(`/api/products/${target.dataset.issue}/stock`, {
        method: "POST",
        body: JSON.stringify({ action: "issue", quantity: 1, reason: "Dashboard issue" }),
      });
      await refresh();
    }
  } catch (error) {
    alert(error.message);
  }
});

setTheme(localStorage.getItem("stockpilot-theme") || "light");
refresh().catch((error) => {
  document.getElementById("kpis").innerHTML = `<div class="kpi"><span>Error</span><strong>${error.message}</strong></div>`;
});
