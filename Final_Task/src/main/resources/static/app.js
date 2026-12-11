const ticketList = document.getElementById("ticketList");
const summaryBox = document.getElementById("summary");
const reportBox = document.getElementById("report");
const messageBox = document.getElementById("message");

const statusFilter = document.getElementById("statusFilter");
const priorityFilter = document.getElementById("priorityFilter");

let messageTimer;

document.getElementById("createTicketForm").addEventListener("submit", createTicket);
document.getElementById("refreshTickets").addEventListener("click", loadTickets);
document.getElementById("refreshReport").addEventListener("click", loadReport);
document.getElementById("exportReport").addEventListener("click", exportReport);
statusFilter.addEventListener("change", loadTickets);
priorityFilter.addEventListener("change", loadTickets);
ticketList.addEventListener("click", handleTicketAction);

loadTickets();

async function createTicket(event) {
    event.preventDefault();
    const deviceName = document.getElementById("deviceName").value.trim();
    const issueDescription = document.getElementById("issueDescription").value.trim();
    const priority = document.getElementById("priority").value;

    try {
        const ticket = await request("/tickets", {
            method: "POST",
            body: {deviceName, issueDescription, priority}
        });
        event.target.reset();
        showMessage(`Заявка ${ticket.id} принята`, "success");
        await loadTickets();
    } catch (error) {
        showMessage(error.message, "error");
    }
}

async function loadTickets() {
    const params = new URLSearchParams();
    if (statusFilter.value) {
        params.set("status", statusFilter.value);
    }
    if (priorityFilter.value) {
        params.set("priority", priorityFilter.value);
    }
    const suffix = params.toString() ? `?${params}` : "";
    try {
        const tickets = await request(`/tickets${suffix}`);
        renderTickets(tickets);
    } catch (error) {
        ticketList.innerHTML = `<p class="hint">Не удалось загрузить заявки: ${escapeHtml(error.message)}</p>`;
    }
}

function renderTickets(tickets) {
    if (!tickets || tickets.length === 0) {
        ticketList.innerHTML = '<p class="hint">Заявок по выбранным фильтрам нет.</p>';
        return;
    }
    ticketList.innerHTML = tickets.map(ticket => {
        const actions = [];
        if (ticket.status === "RECEIVED") {
            actions.push(button(ticket.id, "assign", "Назначить мастера"));
        }
        if (ticket.status === "IN_PROGRESS") {
            actions.push(button(ticket.id, "complete", "Завершить ремонт"));
        }
        if (ticket.status === "READY") {
            actions.push(button(ticket.id, "issue", "Выдать устройство", "danger"));
        }
        actions.push(button(ticket.id, "summary", "Сводка", "secondary"));

        const overdue = isOverdue(ticket);
        return `
            <article class="ticket ${ticket.priority === "URGENT" ? "urgent" : ""}">
                <div class="ticket-top">
                    <h3 class="ticket-title">${escapeHtml(ticket.deviceName)}</h3>
                    <div class="ticket-meta">
                        <span class="badge ${escapeHtml(ticket.priority)}">${escapeHtml(ticket.priority)}</span>
                        <span class="badge ${escapeHtml(ticket.status)}">${escapeHtml(ticket.status)}</span>
                    </div>
                </div>
                <p>${escapeHtml(ticket.issueDescription)}</p>
                <p>id: <code>${escapeHtml(ticket.id)}</code></p>
                <p>Принята: ${formatDate(ticket.receivedAt)} · Срок: ${formatDate(ticket.repairDeadline)}${overdue ? " · просрочена" : ""}</p>
                ${ticket.technicianId ? `<p>Мастер: <code>${escapeHtml(ticket.technicianId)}</code></p>` : ""}
                ${ticket.resolution ? `<p>Работы: ${escapeHtml(ticket.resolution)}</p>` : ""}
                <div class="ticket-actions">${actions.join("")}</div>
            </article>`;
    }).join("");
}

function button(id, action, label, style = "") {
    return `<button type="button" class="small ${style}" data-id="${escapeHtml(id)}" data-action="${action}">${label}</button>`;
}

async function handleTicketAction(event) {
    const target = event.target.closest("button[data-action]");
    if (!target) {
        return;
    }
    const id = target.dataset.id;
    const action = target.dataset.action;
    try {
        if (action === "summary") {
            await showSummary(id);
            return;
        }
        if (action === "assign") {
            const technicianId = prompt("Идентификатор мастера", "tech-1");
            if (technicianId === null) {
                return;
            }
            if (!technicianId.trim()) {
                showMessage("Нужен идентификатор мастера", "error");
                return;
            }
            await changeStatus(id, {
                status: "IN_PROGRESS",
                technicianId: technicianId.trim()
            });
            showMessage("Мастер назначен", "success");
        }
        if (action === "complete") {
            const resolution = prompt("Описание выполненных работ");
            if (resolution === null) {
                return;
            }
            if (!resolution.trim()) {
                showMessage("Нужно описание выполненных работ", "error");
                return;
            }
            await changeStatus(id, {status: "READY", resolution: resolution.trim()});
            showMessage("Ремонт завершён", "success");
        }
        if (action === "issue") {
            if (!confirm("Выдать устройство клиенту?")) {
                return;
            }
            await changeStatus(id, {status: "ISSUED"});
            showMessage("Устройство выдано", "success");
        }
        await loadTickets();
    } catch (error) {
        showMessage(error.message, "error");
    }
}

async function changeStatus(id, body) {
    return request(`/tickets/${encodeURIComponent(id)}/status`, {
        method: "PATCH",
        role: "technician",
        body
    });
}

async function showSummary(id) {
    const summary = await request(`/tickets/${encodeURIComponent(id)}/summary`);
    summaryBox.innerHTML = `
        <div class="card-header">
            <h3>Заявка <code>${escapeHtml(summary.ticketId)}</code></h3>
            <span class="badge ${escapeHtml(summary.status)}">${escapeHtml(summary.status)}</span>
        </div>
        <div class="summary-grid">
            ${estimateMetric("Наличие запчастей", summary.partsAvailability)}
            ${estimateMetric("Срок поставки", summary.deliveryEstimate)}
        </div>`;
}

function estimateMetric(label, estimate) {
    if (estimate && estimate.error) {
        return `<div class="metric error"><span>${label}</span><strong>${escapeHtml(estimate.error)}</strong></div>`;
    }
    return `<div class="metric"><span>${label}</span><strong>${escapeHtml(estimate?.value || "—")}</strong></div>`;
}

async function loadReport() {
    try {
        const report = await request("/reports/workload", {role: "manager"});
        const statuses = ["RECEIVED", "IN_PROGRESS", "READY", "ISSUED"];
        reportBox.innerHTML = `
            <div class="report-grid">
                ${statuses.map(status => `
                    <div class="metric">
                        <span>${status}</span>
                        <strong>${report.byStatus[status] ?? 0}</strong>
                    </div>`).join("")}
                <div class="metric">
                    <span>Просрочено</span>
                    <strong>${report.overdueCount}</strong>
                </div>
            </div>`;
    } catch (error) {
        reportBox.innerHTML = `<p class="hint">Не удалось получить отчёт: ${escapeHtml(error.message)}</p>`;
        showMessage(error.message, "error");
    }
}

async function exportReport() {
    try {
        const result = await request("/reports/workload/export", {
            method: "POST",
            role: "manager"
        });
        showMessage(`CSV сохранён: ${result.file}`, "success");
    } catch (error) {
        showMessage(error.message, "error");
    }
}

async function request(path, options = {}) {
    const {role, ...fetchOptions} = options;
    const headers = new Headers(fetchOptions.headers || {});
    headers.set("Accept", "application/json");

    const authorization = role === "technician"
        ? basicAuthorization(
            document.getElementById("technicianUsername").value,
            document.getElementById("technicianPassword").value)
        : role === "manager"
            ? basicAuthorization(
                document.getElementById("managerUsername").value,
                document.getElementById("managerPassword").value)
            : null;
    if (authorization) {
        headers.set("Authorization", authorization);
    }

    let body = fetchOptions.body;
    if (body && typeof body !== "string") {
        headers.set("Content-Type", "application/json");
        body = JSON.stringify(body);
    }

    const response = await fetch(path, {...fetchOptions, headers, body});
    const text = await response.text();
    let data = null;
    if (text) {
        try {
            data = JSON.parse(text);
        } catch (ignored) {
            data = text;
        }
    }
    if (!response.ok) {
        const code = data && data.code ? ` ${data.code}` : "";
        const detail = data && data.detail ? data.detail : (text || response.statusText);
        throw new Error(`${response.status}${code}: ${detail}`);
    }
    return data;
}

function basicAuthorization(username, password) {
    if (!username || !password) {
        return null;
    }
    return `Basic ${btoa(`${username}:${password}`)}`;
}

function isOverdue(ticket) {
    if (ticket.status !== "RECEIVED" && ticket.status !== "IN_PROGRESS") {
        return false;
    }
    return Date.now() > new Date(ticket.repairDeadline).getTime();
}

function formatDate(value) {
    if (!value) {
        return "—";
    }
    return new Date(value).toLocaleString("ru-RU");
}

function showMessage(text, type = "success") {
    messageBox.textContent = text;
    messageBox.className = `message visible ${type}`;
    clearTimeout(messageTimer);
    messageTimer = setTimeout(() => {
        messageBox.className = "message";
    }, 5000);
}

function escapeHtml(value) {
    return String(value ?? "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#039;");
}
