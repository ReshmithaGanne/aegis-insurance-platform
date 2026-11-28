const API = window.API_BASE_URL || localStorage.getItem('AEGIS_API_URL') || 'http://localhost:8080/api';
let token = null, user = null;
const $ = id => document.getElementById(id);

function msg(t, err = false) {
    const el = $('message');
    if (!el) return;
    el.textContent = t;
    el.style.color = err ? '#b42318' : '#1455a3';
}

async function request(path, opts = {}) {
    const headers = { 'Content-Type': 'application/json', ...(opts.headers || {}) };
    if (token) headers.Authorization = 'Bearer ' + token;
    const r = await fetch(API + path, { ...opts, headers });
    let data;
    try { data = await r.json(); } catch { data = {}; }
    if (!r.ok) throw new Error(data.error || data.message || `Request failed (${r.status})`);
    return data;
}

function signedIn() {
    $('auth').hidden = true;
    $('content').hidden = false;
    $('identity').textContent = `${user.fullName} · ${user.role}`;
    view('dashboard');
}

function escapeHtml(s) {
    return String(s ?? '').replace(/[&<>"']/g, c => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[c]));
}

function renderItems(data) {
    if (!data || !data.length) return '<p class="muted">No records found.</p>';
    return data.map(x => `
        <article class="item">
            <strong>${escapeHtml(x.claimNumber || x.policyNumber || x.fullName || 'Record #' + x.id)}</strong>
            <p>${escapeHtml(x.status || x.policyType || x.email || '')}</p>
            <p class="muted">${escapeHtml(JSON.stringify(x))}</p>
        </article>
    `).join('');
}

async function view(which) {
    $('view-title').textContent = ({
        dashboard: 'Dashboard',
        policies: 'Policies',
        submit: 'Submit a claim',
        claims: 'My claims',
        approvals: 'Pending approvals'
    })[which] || which;

    const el = $('view-content');
    try {
        if (which === 'dashboard') {
            el.innerHTML = `
                <h3>Welcome back, ${escapeHtml(user.fullName)}</h3>
                <p>Use the navigation above to view policies, submit a claim, track decisions, or verify audit provenance.</p>
                <div class="item">
                    <strong>Logged-in Role</strong>
                    <p><span class="badge badge-info">${escapeHtml(user.role)}</span></p>
                    <p class="muted">Email: ${escapeHtml(user.email)} | ID: ${escapeHtml(user.id)}</p>
                </div>
            `;
        }

        if (which === 'policies') {
            const d = await request('/policies');
            const rows = d.content || d || [];
            
            let createPolicyHtml = '';
            if (user && (user.role === 'ADMIN' || user.role === 'ADJUSTER')) {
                createPolicyHtml = `
                    <div class="panel" style="background:#f8fafc; border:1px solid #cbd5e1; margin-bottom:20px;">
                        <h4>+ Create New Insurance Policy (Admin/Adjuster)</h4>
                        <form id="create-policy-form">
                            <div class="grid">
                                <label>Policy Number<input name="policyNumber" required placeholder="POL-2026-001"></label>
                                <label>Policyholder ID<input name="policyholderId" type="number" required placeholder="1"></label>
                                <label>Policy Type
                                    <select name="policyType">
                                        <option value="PROPERTY">Property</option>
                                        <option value="VEHICLE">Vehicle</option>
                                        <option value="HEALTH">Health</option>
                                        <option value="LIFE">Life</option>
                                    </select>
                                </label>
                                <label>Coverage Amount ($)<input name="coverageAmount" type="number" step="0.01" min="0.01" required value="50000.00"></label>
                                <label>Premium Amount ($)<input name="premiumAmount" type="number" step="0.01" min="0.00" required value="500.00"></label>
                                <label>Start Date<input name="startDate" type="date" required value="2026-01-01"></label>
                                <label>End Date<input name="endDate" type="date" required value="2027-12-31"></label>
                            </div>
                            <div class="actions">
                                <button type="submit">Create Policy</button>
                            </div>
                        </form>
                    </div>
                `;
            }

            el.innerHTML = `
                ${createPolicyHtml}
                <h3>Available Policies</h3>
                ${renderItems(rows)}
            `;

            const form = $('create-policy-form');
            if (form) {
                form.onsubmit = async e => {
                    e.preventDefault();
                    const f = new FormData(e.target);
                    const body = Object.fromEntries(f.entries());
                    body.policyholderId = +body.policyholderId;
                    body.coverageAmount = +body.coverageAmount;
                    body.premiumAmount = +body.premiumAmount;
                    try {
                        const created = await request('/policies', { method: 'POST', body: JSON.stringify(body) });
                        msg('Policy created: ' + created.policyNumber);
                        view('policies');
                    } catch (err) {
                        msg(err.message, true);
                    }
                };
            }
        }

        if (which === 'submit') {
            el.innerHTML = `
                <h3>Claim Details</h3>
                <form id="claim-form">
                    <div class="grid">
                        <label>Policy ID<input name="policyId" type="number" required placeholder="e.g. 1"></label>
                        <label>Policyholder ID<input name="policyholderId" type="number" value="${user.id}" required></label>
                        <label>Claim Type<input name="claimType" required placeholder="Vehicle, health, property"></label>
                        <label>Incident Date<input name="incidentDate" type="date" required value="2026-06-15"></label>
                        <label>Claim Amount ($)<input name="claimAmount" type="number" min=".01" step=".01" required value="1200.00"></label>
                    </div>
                    <label>Incident Description<textarea name="incidentDescription" required maxlength="2000" placeholder="Provide event details for the claim"></textarea></label>
                    <div class="actions"><button>Submit Claim</button></div>
                </form>
            `;
            $('claim-form').onsubmit = async e => {
                e.preventDefault();
                const f = new FormData(e.target);
                const body = Object.fromEntries(f.entries());
                body.policyId = +body.policyId;
                body.policyholderId = +body.policyholderId;
                body.claimAmount = +body.claimAmount;
                try {
                    const d = await request('/claims', { method: 'POST', body: JSON.stringify(body) });
                    msg('Claim submitted: ' + d.claimNumber);
                    view('claims');
                } catch (err) {
                    msg(err.message, true);
                }
            };
        }

        if (which === 'claims') {
            const claims = await request('/claims/my-claims?policyholderId=' + user.id);
            if (!claims || !claims.length) {
                el.innerHTML = '<h3>Your Claims</h3><p class="muted">No claims submitted yet.</p>';
            } else {
                el.innerHTML = '<h3>Your Claims</h3>' + claims.map(c => `
                    <article class="item">
                        <div style="display:flex; justify-content:space-between; align-items:center;">
                            <strong>${escapeHtml(c.claimNumber)}</strong>
                            <span class="badge ${c.status === 'APPROVED' ? 'badge-success' : c.status === 'REJECTED' ? 'badge-danger' : 'badge-info'}">${escapeHtml(c.status)}</span>
                        </div>
                        <p>${escapeHtml(c.claimType)} · $${escapeHtml(c.claimAmount)} · Incident: ${escapeHtml(c.incidentDate)}</p>
                        <p class="muted">${escapeHtml(c.incidentDescription)}</p>
                        ${c.rejectionReason ? `<p style="color:#b91c1c;"><strong>Reason:</strong> ${escapeHtml(c.rejectionReason)}</p>` : ''}
                        <div style="margin-top:12px;">
                            <button class="secondary" onclick="verifyClaimAudit(${c.id})">🛡️ Verify Cryptographic Audit Chain</button>
                            <div id="audit-result-${c.id}" class="audit-box" style="display:none;"></div>
                        </div>
                    </article>
                `).join('');
            }
        }

        if (which === 'approvals') {
            const d = await request('/approvals/pending');
            if (!d || !d.length) {
                el.innerHTML = '<h3>Claims Awaiting Review</h3><p class="muted">No pending approvals at this time.</p>';
            } else {
                el.innerHTML = '<h3>Claims Awaiting Review</h3>' + d.map(c => `
                    <article class="item">
                        <div style="display:flex; justify-content:space-between; align-items:center;">
                            <strong>${escapeHtml(c.claimNumber)}</strong>
                            <span class="badge badge-info">${escapeHtml(c.status)}</span>
                        </div>
                        <p>${escapeHtml(c.claimType)} · $${escapeHtml(c.claimAmount)} · Incident: ${escapeHtml(c.incidentDate)}</p>
                        <p class="muted">${escapeHtml(c.incidentDescription)}</p>
                        <label>Decision
                            <select id="decision-${c.id}">
                                <option value="APPROVED">APPROVED</option>
                                <option value="REJECTED">REJECTED</option>
                                <option value="REQUIRES_INFORMATION">REQUIRES_INFORMATION</option>
                            </select>
                        </label>
                        <label>Decision Rationale / Reason
                            <textarea id="reason-${c.id}">Reviewed and validated against policy limits</textarea>
                        </label>
                        <div class="actions" style="margin-top:10px;">
                            <button onclick="decide(${c.id})">Submit Decision</button>
                            <button class="secondary" onclick="verifyClaimAudit(${c.id})">🛡️ Verify Cryptographic Audit</button>
                        </div>
                        <div id="audit-result-${c.id}" class="audit-box" style="display:none;"></div>
                    </article>
                `).join('');
            }
        }
    } catch (e) {
        el.innerHTML = '<p class="muted">' + escapeHtml(e.message) + '</p>';
        msg(e.message, true);
    }
}

window.decide = async id => {
    try {
        const decision = $('decision-' + id).value;
        const reason = $('reason-' + id).value;
        await request('/approvals/claim/' + id + '/decision', {
            method: 'POST',
            body: JSON.stringify({ decision, reason, reviewer: user.email })
        });
        msg('Decision recorded successfully.');
        view('approvals');
    } catch (e) {
        msg(e.message, true);
    }
};

window.verifyClaimAudit = async claimId => {
    const box = $('audit-result-' + claimId);
    if (!box) return;
    box.style.display = 'block';
    box.innerHTML = '<em>Verifying cryptographic SHA-256 chain of custody...</em>';

    try {
        const audit = await request('/claims/' + claimId + '/verify-audit');
        const history = await request('/claims/' + claimId + '/history');

        if (audit.status === 'VERIFIED_INTACT') {
            let historyHtml = (history || []).map((h, i) => `
                <div class="audit-chain-item">
                    <strong>Block #${i + 1} [${escapeHtml(h.status)}]</strong> by ${escapeHtml(h.actor)} at ${escapeHtml(h.changedAt)}<br>
                    <small>Prev Hash: ${escapeHtml(h.previousHash || 'GENESIS')}</small><br>
                    <small>Hash: <span style="color:#0369a1;">${escapeHtml(h.hash || 'N/A')}</span></small><br>
                    <em>Note: "${escapeHtml(h.note || '')}"</em>
                </div>
            `).join('');

            box.innerHTML = `
                <div style="margin-bottom:8px;">
                    <span class="badge badge-success">✅ Cryptographic Chain Intact</span>
                    <strong>${audit.totalEntries} Block(s) Verified</strong>
                </div>
                <div><strong>Latest Chain Fingerprint:</strong> <code>${escapeHtml(audit.latestHash)}</code></div>
                <div style="margin-top:10px;">${historyHtml}</div>
            `;
        } else {
            box.innerHTML = `
                <span class="badge badge-danger">⚠️ TAMPER DETECTED</span>
                <p style="color:#b91c1c;"><strong>Failed on Entry ID:</strong> ${escapeHtml(audit.failedEntryId)}</p>
                <p><strong>Reason:</strong> ${escapeHtml(audit.reason)}</p>
            `;
        }
    } catch (err) {
        box.innerHTML = `<span style="color:#b91c1c;">Error verifying audit: ${escapeHtml(err.message)}</span>`;
    }
};

$('login').onclick = async () => {
    try {
        const d = await request('/auth/login', {
            method: 'POST',
            body: JSON.stringify({
                email: $('email').value,
                password: $('password').value
            })
        });
        token = d.token;
        user = d.user;
        signedIn();
        msg('Signed in successfully.');
    } catch (e) {
        msg(e.message, true);
    }
};

$('show-register').onclick = () => {
    $('register-fields').hidden = !$('register-fields').hidden;
};

$('register').onclick = async () => {
    try {
        await request('/auth/register', {
            method: 'POST',
            body: JSON.stringify({
                fullName: $('fullName').value,
                email: $('email').value,
                password: $('password').value,
                role: $('role').value
            })
        });
        msg('Account created. Sign in with your email and password.');
        $('register-fields').hidden = true;
    } catch (e) {
        msg(e.message, true);
    }
};

document.querySelectorAll('[data-view]').forEach(b => {
    b.onclick = () => view(b.dataset.view);
});

$('logout').onclick = () => {
    token = null;
    user = null;
    $('auth').hidden = false;
    $('content').hidden = true;
    msg('Signed out.');
};
