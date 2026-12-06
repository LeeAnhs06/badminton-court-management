const state = {
    accessToken: localStorage.getItem('sb_access_token'),
    refreshToken: localStorage.getItem('sb_refresh_token'),
    user: JSON.parse(localStorage.getItem('sb_user') || 'null'),
    activeCourtId: null,
    selectedSlotId: null,
    selectedSlotText: null
};

const PLACEHOLDER_IMG = 'https://images.unsplash.com/photo-1626224583764-f87db24ac4ea?auto=format&fit=crop&w=900&q=80';

document.addEventListener('DOMContentLoaded', () => {
    const tomorrow = new Date(Date.now() + 86400000).toISOString().split('T')[0];
    document.getElementById('filterDate').value = tomorrow;
    document.getElementById('modalDate').value = tomorrow;

    document.querySelectorAll('.nav-btn').forEach(btn => {
        btn.addEventListener('click', () => switchView(btn.dataset.view));
    });

    renderAuthBar();
    loadCourts();
});

function formatVnd(amount) {
    return Number(amount || 0).toLocaleString('vi-VN') + ' VND';
}

function showToast(message, type = 'info') {
    const container = document.getElementById('toastContainer');
    const toast = document.createElement('div');
    toast.className = `toast ${type}`;
    toast.textContent = message;
    container.appendChild(toast);
    setTimeout(() => toast.remove(), 3600);
}

async function apiFetch(url, options = {}) {
    const headers = { ...(options.headers || {}) };
    if (state.accessToken) {
        headers['Authorization'] = `Bearer ${state.accessToken}`;
    }
    if (options.body && !(options.body instanceof FormData)) {
        headers['Content-Type'] = 'application/json';
    }

    const res = await fetch(url, { ...options, headers });
    if (res.status === 204) return null;
    const payload = await res.json().catch(() => ({}));

    if (!res.ok) {
        if (res.status === 401 && state.accessToken) {
            clearSession();
        }
        throw new Error(payload.message || `Request failed (${res.status})`);
    }
    return payload;
}

function saveSession(loginData) {
    state.accessToken = loginData.accessToken;
    state.refreshToken = loginData.refreshToken;
    state.user = loginData.user;
    localStorage.setItem('sb_access_token', state.accessToken);
    localStorage.setItem('sb_refresh_token', state.refreshToken);
    localStorage.setItem('sb_user', JSON.stringify(state.user));
    renderAuthBar();
}

function clearSession() {
    state.accessToken = null;
    state.refreshToken = null;
    state.user = null;
    localStorage.removeItem('sb_access_token');
    localStorage.removeItem('sb_refresh_token');
    localStorage.removeItem('sb_user');
    renderAuthBar();
    switchView('courts');
}

function renderAuthBar() {
    const authBar = document.getElementById('authBar');
    const navMyBookings = document.getElementById('navMyBookings');
    const navManager = document.getElementById('navManager');

    if (state.user) {
        navMyBookings.hidden = false;
        navManager.hidden = !(state.user.role === 'MANAGER' || state.user.role === 'ADMIN');
        authBar.innerHTML = `
            <div class="user-pill">
                <span>${escapeHtml(state.user.fullName)}</span>
                <span class="role-badge">${escapeHtml(state.user.role)}</span>
            </div>
            <button class="btn btn-sm btn-outline" onclick="logout()">Logout</button>
        `;
    } else {
        navMyBookings.hidden = true;
        navManager.hidden = true;
        authBar.innerHTML = `
            <button class="btn btn-sm btn-outline" onclick="openAuthModal(false)">Sign In</button>
            <button class="btn btn-sm btn-primary" onclick="openAuthModal(true)">Register</button>
        `;
    }
}

function switchView(viewName) {
    document.querySelectorAll('.view').forEach(el => el.hidden = true);
    document.getElementById(`view-${viewName}`).hidden = false;

    document.querySelectorAll('.nav-btn').forEach(btn => {
        btn.classList.toggle('active', btn.dataset.view === viewName);
    });

    if (viewName === 'courts') loadCourts();
    if (viewName === 'my-bookings') loadMyBookings();
    if (viewName === 'manager') {
        loadDashboardStats();
        loadManagerBookings();
    }
}

async function quickLogin(username, password) {
    try {
        const res = await apiFetch('/api/v1/auth/login', {
            method: 'POST',
            body: JSON.stringify({ username, password })
        });
        saveSession(res.data);
        showToast(`Signed in as ${res.data.user.username} (${res.data.user.role})`, 'success');
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function logout() {
    try {
        await apiFetch('/api/v1/auth/logout', {
            method: 'POST',
            body: JSON.stringify({ refreshToken: state.refreshToken })
        });
    } catch (_) {
        // Ignore token errors during local sign-out
    }
    clearSession();
    showToast('Signed out', 'info');
}

function openAuthModal(registerMode) {
    toggleAuthMode(registerMode);
    document.getElementById('authModal').hidden = false;
}

function closeAuthModal() {
    document.getElementById('authModal').hidden = true;
}

function toggleAuthMode(isRegister) {
    document.getElementById('loginForm').hidden = isRegister;
    document.getElementById('registerForm').hidden = !isRegister;
    document.getElementById('authModalTitle').textContent = isRegister ? 'Create Account' : 'Sign In';
}

async function handleLogin(e) {
    e.preventDefault();
    try {
        const res = await apiFetch('/api/v1/auth/login', {
            method: 'POST',
            body: JSON.stringify({
                username: document.getElementById('loginUsername').value,
                password: document.getElementById('loginPassword').value
            })
        });
        saveSession(res.data);
        closeAuthModal();
        showToast('Welcome back!', 'success');
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function handleRegister(e) {
    e.preventDefault();
    try {
        await apiFetch('/api/v1/auth/register', {
            method: 'POST',
            body: JSON.stringify({
                username: document.getElementById('regUsername').value,
                fullName: document.getElementById('regFullName').value,
                email: document.getElementById('regEmail').value,
                phoneNumber: document.getElementById('regPhone').value,
                password: document.getElementById('regPassword').value
            })
        });
        showToast('Account created! Please sign in.', 'success');
        toggleAuthMode(false);
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function loadCourts() {
    const keyword = document.getElementById('filterKeyword').value.trim();
    const courtType = document.getElementById('filterCourtType').value;
    const params = new URLSearchParams({ page: 0, size: 20 });
    if (keyword) params.set('keyword', keyword);
    if (courtType) params.set('courtType', courtType);

    try {
        const res = await apiFetch(`/api/v1/courts?${params.toString()}`);
        const courts = res.data.content || [];
        const grid = document.getElementById('courtsGrid');

        if (!courts.length) {
            grid.innerHTML = '<div class="card" style="padding:20px">No courts match your filters.</div>';
            return;
        }

        grid.innerHTML = courts.map(court => `
            <article class="card court-card">
                <img class="court-img" src="${escapeHtml((court.imageUrls && court.imageUrls[0]) || PLACEHOLDER_IMG)}" alt="${escapeHtml(court.name)}">
                <div class="court-body">
                    <div class="court-tags">
                        <span class="tag">${escapeHtml(court.courtType)}</span>
                        <span class="tag">${escapeHtml(court.surfaceType)}</span>
                        ${!court.available ? '<span class="tag unavailable">Maintenance</span>' : ''}
                    </div>
                    <h3 class="court-title">${escapeHtml(court.name)}</h3>
                    <p class="muted">${escapeHtml(court.location)}</p>
                    <p class="muted">${escapeHtml(court.description || '')}</p>
                    <div class="court-footer">
                        <span class="price">${formatVnd(court.pricePerHour)}/hr</span>
                        <button class="btn btn-sm btn-primary" onclick="openCourtModal(${court.id})">View Slots</button>
                    </div>
                </div>
            </article>
        `).join('');
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function openCourtModal(courtId) {
    state.activeCourtId = courtId;
    state.selectedSlotId = null;
    document.getElementById('modalDate').value = document.getElementById('filterDate').value;
    document.getElementById('bookingConfirmBox').hidden = true;
    document.getElementById('courtModal').hidden = false;
    await refreshCourtSlots();
}

function closeCourtModal() {
    document.getElementById('courtModal').hidden = true;
}

async function refreshCourtSlots() {
    const date = document.getElementById('modalDate').value;
    state.selectedSlotId = null;
    document.getElementById('bookingConfirmBox').hidden = true;

    try {
        const res = await apiFetch(`/api/v1/courts/${state.activeCourtId}?date=${date}`);
        const detail = res.data;
        document.getElementById('modalCourtTitle').textContent = detail.name;
        document.getElementById('modalCourtMeta').textContent = `${detail.location} · ${formatVnd(detail.pricePerHour)}/hr`;

        const slotsGrid = document.getElementById('slotsGrid');
        slotsGrid.innerHTML = detail.timeSlots.map(slot => `
            <button class="slot-btn ${slot.status}"
                    ${slot.status !== 'AVAILABLE' ? 'disabled' : ''}
                    onclick="selectSlot(this, ${slot.timeSlotId}, '${slot.startTime} - ${slot.endTime}')">
                <div>${slot.startTime} - ${slot.endTime}</div>
                <small>${slot.status}</small>
            </button>
        `).join('');
    } catch (err) {
        showToast(err.message, 'error');
    }
}

function selectSlot(btn, slotId, slotText) {
    document.querySelectorAll('.slot-btn.selected').forEach(el => el.classList.remove('selected'));
    btn.classList.add('selected');
    state.selectedSlotId = slotId;
    state.selectedSlotText = slotText;
    const date = document.getElementById('modalDate').value;
    document.getElementById('selectedSlotSummary').textContent = `Selected slot: ${date} (${slotText})`;
    document.getElementById('bookingConfirmBox').hidden = false;
}

async function submitBooking() {
    if (!state.user) {
        closeCourtModal();
        openAuthModal(false);
        showToast('Please sign in to book a court', 'info');
        return;
    }

    try {
        const res = await apiFetch('/api/v1/customer/bookings', {
            method: 'POST',
            body: JSON.stringify({
                courtId: state.activeCourtId,
                bookingDate: document.getElementById('modalDate').value,
                timeSlotId: state.selectedSlotId,
                notes: document.getElementById('bookingNotes').value.trim() || null
            })
        });
        showToast(`Booked! Code: ${res.data.bookingCode}`, 'success');
        document.getElementById('bookingNotes').value = '';
        await refreshCourtSlots();
    } catch (err) {
        showToast(err.message, 'error');
        await refreshCourtSlots();
    }
}

async function loadMyBookings() {
    if (!state.user) return;
    const status = document.getElementById('myBookingStatusFilter').value;
    const params = new URLSearchParams({ page: 0, size: 20 });
    if (status) params.set('status', status);

    try {
        const res = await apiFetch(`/api/v1/customer/bookings/my-bookings?${params.toString()}`);
        const bookings = res.data.content || [];
        const container = document.getElementById('myBookingsList');

        if (!bookings.length) {
            container.innerHTML = '<div class="card" style="padding:20px">No bookings found.</div>';
            return;
        }

        container.innerHTML = bookings.map(b => `
            <div class="card booking-card">
                <div>
                    <strong>${escapeHtml(b.bookingCode)}</strong> · ${escapeHtml(b.courtName)}
                    <div class="muted">${b.bookingDate} | ${escapeHtml(b.timeSlot)} | ${formatVnd(b.totalPrice)}</div>
                    <div style="margin-top:6px;display:flex;gap:8px;flex-wrap:wrap">
                        <span class="status-pill status-${b.status}">${b.status}</span>
                        <span class="status-pill status-${b.paymentStatus}">${b.paymentStatus}${b.paymentMethod ? ' (' + b.paymentMethod + ')' : ''}</span>
                    </div>
                </div>
                <div style="display:flex;gap:8px">
                    ${(b.paymentStatus === 'UNPAID' && (b.status === 'PENDING' || b.status === 'CONFIRMED'))
                        ? `<button class="btn btn-sm btn-primary" onclick="payBooking(${b.id})">Pay (VNPay)</button>` : ''}
                    ${(b.status === 'PENDING' || b.status === 'CONFIRMED')
                        ? `<button class="btn btn-sm btn-danger" onclick="cancelBooking(${b.id})">Cancel</button>` : ''}
                </div>
            </div>
        `).join('');
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function payBooking(bookingId) {
    try {
        await apiFetch(`/api/v1/customer/bookings/${bookingId}/pay`, {
            method: 'POST',
            body: JSON.stringify({ paymentMethod: 'VNPAY' })
        });
        showToast('Payment completed via VNPay', 'success');
        loadMyBookings();
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function cancelBooking(bookingId) {
    try {
        await apiFetch(`/api/v1/customer/bookings/${bookingId}/cancel`, {
            method: 'PUT',
            body: JSON.stringify({ reason: 'Cancelled via Web Demo UI' })
        });
        showToast('Booking cancelled', 'info');
        loadMyBookings();
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function loadDashboardStats() {
    try {
        const res = await apiFetch('/api/v1/manager/dashboard/stats');
        const s = res.data;
        document.getElementById('kpiGrid').innerHTML = `
            <div class="card kpi-card"><div class="kpi-label">Total Paid Revenue</div><div class="kpi-value">${formatVnd(s.totalRevenue)}</div></div>
            <div class="card kpi-card"><div class="kpi-label">Pending Approvals</div><div class="kpi-value">${s.pendingBookings}</div></div>
            <div class="card kpi-card"><div class="kpi-label">Total Bookings</div><div class="kpi-value">${s.totalBookings}</div></div>
            <div class="card kpi-card"><div class="kpi-label">Active Courts</div><div class="kpi-value">${s.activeCourts} / ${s.totalCourts}</div></div>
        `;
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function loadManagerBookings() {
    const status = document.getElementById('managerStatusFilter').value;
    const params = new URLSearchParams({ page: 0, size: 25 });
    if (status) params.set('status', status);

    try {
        const res = await apiFetch(`/api/v1/manager/bookings?${params.toString()}`);
        const rows = res.data.content || [];
        document.getElementById('managerBookingsBody').innerHTML = rows.map(b => `
            <tr>
                <td><strong>${escapeHtml(b.bookingCode)}</strong></td>
                <td>${escapeHtml(b.customerName)}<br><small class="muted">@${escapeHtml(b.username)}</small></td>
                <td>${escapeHtml(b.courtName)}</td>
                <td>${b.bookingDate}<br><small class="muted">${escapeHtml(b.timeSlot)}</small></td>
                <td>${formatVnd(b.totalPrice)}</td>
                <td><span class="status-pill status-${b.status}">${b.status}</span></td>
                <td><span class="status-pill status-${b.paymentStatus}">${b.paymentStatus}</span></td>
                <td style="display:flex;gap:6px;flex-wrap:wrap">
                    ${b.status === 'PENDING' ? `
                        <button class="btn btn-sm btn-success" onclick="managerAction(${b.id}, 'approve')">Approve</button>
                        <button class="btn btn-sm btn-danger" onclick="managerAction(${b.id}, 'reject')">Reject</button>
                    ` : ''}
                    ${b.status === 'CONFIRMED' ? `
                        <button class="btn btn-sm btn-primary" onclick="managerAction(${b.id}, 'complete')">Complete</button>
                    ` : ''}
                </td>
            </tr>
        `).join('');
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function managerAction(bookingId, action) {
    try {
        await apiFetch(`/api/v1/manager/bookings/${bookingId}/${action}`, {
            method: 'PUT',
            body: action === 'reject' ? JSON.stringify({ reason: 'Rejected by manager' }) : undefined
        });
        showToast(`Booking ${action}d`, 'success');
        loadDashboardStats();
        loadManagerBookings();
    } catch (err) {
        showToast(err.message, 'error');
    }
}

function openCreateCourtModal() {
    document.getElementById('createCourtModal').hidden = false;
}

function closeCreateCourtModal() {
    document.getElementById('createCourtModal').hidden = true;
}

async function handleCreateCourt(e) {
    e.preventDefault();
    try {
        await apiFetch('/api/v1/manager/courts', {
            method: 'POST',
            body: JSON.stringify({
                name: document.getElementById('newCourtName').value,
                location: document.getElementById('newCourtLocation').value,
                courtType: document.getElementById('newCourtType').value,
                surfaceType: document.getElementById('newCourtSurface').value,
                pricePerHour: Number(document.getElementById('newCourtPrice').value),
                description: document.getElementById('newCourtDesc').value,
                available: true
            })
        });
        closeCreateCourtModal();
        showToast('New court created!', 'success');
        loadDashboardStats();
        loadCourts();
    } catch (err) {
        showToast(err.message, 'error');
    }
}

function escapeHtml(value) {
    return String(value ?? '')
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;');
}
