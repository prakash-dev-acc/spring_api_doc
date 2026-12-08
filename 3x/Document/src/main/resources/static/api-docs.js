/* ============================================================
 api-docs.js — API Documentation page logic
 ============================================================ */

(function () {
    const U = window.RealmUtils;

    let allApis = [];
    let selectedApi = null;
    let currentMethod = 'ALL';
    let currentSearch = '';

    // ---- Init ----
    document.addEventListener('DOMContentLoaded', () => {
        loadApis();
        setupFilters();
        setupSearch();
        setupTabSwitching();
        setupCollapseAll();
    });

    // ---- Collapse All ----
    function setupCollapseAll() {
        const icon = document.getElementById('collapseAllIcon');
        if (!icon) return;
        icon.addEventListener('click', () => {
            document.querySelectorAll('.api-group').forEach(el => el.classList.add('collapsed'));
        });
    }

    // ---- Load APIs ----
    async function loadApis() {
        try {
            const r = await fetch('./docs/data');
            if (!r.ok)
                throw new Error(r.status);
            allApis = await r.json();
            renderGroups();
            updateStats();
        } catch (e) {
            document.getElementById('apiGroups').innerHTML =
                    `<div class="sidebar-loading" style="color:var(--red)"><i class="fas fa-exclamation-circle"></i><span>Failed to load APIs</span></div>`;
        }
    }

    // ---- Stats on empty state ----
    function updateStats() {
        const methods = new Set(allApis.map(a => a.method));
        const groups = U.groupApis(allApis);
        document.getElementById('statApiCount').textContent = allApis.length;
        document.getElementById('statGroupCount').textContent = Object.keys(groups).length;
        document.getElementById('statMethodCount').textContent = methods.size;
    }

    // ---- Render Sidebar Groups ----
    function renderGroups() {
        const search = currentSearch.toLowerCase();
        let apis = allApis;

        // Method filter
        if (currentMethod !== 'ALL') {
            apis = apis.filter(a => (a.method || '').toUpperCase() === currentMethod);
        }

        // Search filter
        if (search) {
            apis = apis.filter(a =>
                (a.name || '').toLowerCase().includes(search) ||
                        (a.reqCode || '').toLowerCase().includes(search) ||
                        (a.description || '').toLowerCase().includes(search)
            );
        }

        const groups = U.groupApis(apis);
        const container = document.getElementById('apiGroups');

        if (Object.keys(groups).length === 0) {
            container.innerHTML = `<div class="sidebar-loading" style="color:var(--text-3)"><i class="fas fa-search"></i><span>No APIs match</span></div>`;
            return;
        }

        container.innerHTML = Object.entries(groups).map(([name, items]) => `
            <div class="api-group" data-group="${U.esc(name)}">
                <div class="group-header" onclick="toggleGroup('${U.esc(name)}')">
                    <div class="group-icon"><i class="fas fa-layer-group"></i></div>
                    <span class="group-name">${U.esc(name)}</span>
                    <span class="group-count">${items.length}</span>
                    <i class="fas fa-chevron-down group-chevron"></i>
                </div>
                <div class="group-items">
                    ${items.map(api => {
                const mc = U.methodClass(api.method);
                const isActive = selectedApi && selectedApi.reqCode === api.reqCode;
                return `
                        <div class="api-item ${isActive ? 'active' : ''}"
                             data-reqcode="${U.esc(api.reqCode || '')}"
                             onclick="selectApi('${U.esc(api.reqCode || '')}')">
                            <div class="api-item-content">
                                <div class="api-item-header">
                                    <span class="method-pill ${mc}">${U.esc(api.method || 'GET')}</span>
                                    <span class="api-item-name">${U.esc(api.name || 'Unnamed')}</span>
                                </div>
                                <span class="api-item-code">${U.esc(api.reqCode || '')}</span>
                            </div>
                        </div>`;
            }).join('')}
                </div>
            </div>
        `).join('');
    }

    // ---- Toggle Group Collapse ----
    window.toggleGroup = function (name) {
        const el = document.querySelector(`.api-group[data-group="${name}"]`);
        if (el)
            el.classList.toggle('collapsed');
    };

    // ---- Select API ----
    window.selectApi = function (reqCode) {
        if (!reqCode)
            return;
        selectedApi = allApis.find(a => a.reqCode === reqCode);
        if (!selectedApi)
            return;

        // Update sidebar active state
        document.querySelectorAll('.api-item').forEach(el => {
            el.classList.toggle('active', el.dataset.reqcode === reqCode);
        });

        // Show workspace
        document.getElementById('contentEmpty').style.display = 'none';
        document.getElementById('apiWorkspace').style.display = 'flex';

        // Fill workspace header
        const mc = U.methodClass(selectedApi.method);
        document.getElementById('wsMethod').textContent = selectedApi.method || 'GET';
        document.getElementById('wsMethod').className = `ws-method ${mc}`;
        document.getElementById('wsName').textContent = selectedApi.name || 'Unnamed';
        document.getElementById('wsCode').textContent = selectedApi.reqCode || '';
        document.getElementById('wsUrl').textContent = selectedApi.url || '';
//        document.getElementById('wsDesc').innerHTML = (selectedApi.description || '').replace(/\n/g, '<br>');
        renderDescription(selectedApi.description || '');

        // Switch to docs tab by default
        switchTab('docs');
        renderDocs(selectedApi);
    };

    // ----Start Description: first sentence + inline "...continue" toggle ----
    function getFirstSentence(text) {
        if (!text) return '';
        const match = text.match(/^[^.!?]*[.!?]/);
        return match ? match[0].trim() : text.trim();
    }

    let descExpanded = false;

    function renderDescription(fullText) {
        const descEl = document.getElementById('wsDesc');
        if (!descEl) return;

        const firstSentence = getFirstSentence(fullText);
        const hasMore = fullText.trim().length > firstSentence.length;
        descExpanded = false;

        const htmlFull = U.esc(fullText).replace(/\n/g, '<br>');
        const htmlShort = U.esc(firstSentence).replace(/\n/g, '<br>');

        function paint() {
            if (!hasMore) {
                descEl.innerHTML = htmlFull || '-';
                return;
            }
            descEl.innerHTML = descExpanded
                ? `${htmlFull} <span class="desc-inline-toggle" id="descToggleBtn">Show less</span>`
                : `${htmlShort}<span class="desc-inline-toggle" id="descToggleBtn"> ...continue</span>`;

            const btn = document.getElementById('descToggleBtn');
            if (btn) {
                btn.onclick = () => {
                    descExpanded = !descExpanded;
                    paint();
                };
            }
        }
        paint();
    }
    // ----End Description: first sentence + inline "...continue" toggle ----

    // ---- Render Documentation ----
    function renderDocs(api) {
        const container = document.getElementById('docsContent');
        let html = '';

        // Headers
        if (api.headers && api.headers.length)
            html += renderFieldSection('Headers', 'fa-envelope', api.headers, true);

        // Path Variables
        if (api.pathVariables && api.pathVariables.length)
            html += renderFieldSection('Path Variables', 'fa-link', api.pathVariables, false);

        // Query Params
        if (api.queryParams && api.queryParams.length)
            html += renderFieldSection('Query Parameters', 'fa-search', api.queryParams, false);

        // Form Params (for x-www-form-urlencoded / multipart bodies)
        if (api.formParams && api.formParams.length)
            html += renderFieldSection('Form Parameters', 'fa-list-alt', api.formParams, false);

        // Request Body
        if (api.requestBody && api.requestBody.length)
            html += renderFieldSection('Request Body', 'fa-code', api.requestBody, false, true);

        // Filters
        if (api.filterInfos && api.filterInfos.length)
            html += renderFilterSection(api.filterInfos);

        // Additional Info
        if (api.additionalInfo)
            html += `<div class="doc-section" style="padding:12px 14px;color:var(--text-2);font-size:12px;line-height:1.7;">${U.esc(api.additionalInfo)}</div>`;

        // Example Request
        if (api.exampleRequest)
            html += renderExampleSection(api.exampleRequest, 'Request Example', 'fa-code', 'req');

        // ---- Response layer ----

        // Response Body (field table, supports nested fields just like Request Body)
        if (api.responseBody && api.responseBody.length)
            html += renderFieldSection('Response Body', 'fa-reply', api.responseBody, false, true);

        // Response Codes / Status meanings (optional, e.g. [{code:200, description:'...'}, ...])
        if (api.responseCodes && api.responseCodes.length)
            html += renderResponseCodesSection(api.responseCodes);

        // Example Response
        if (api.exampleResponse)
            html += renderExampleSection(api.exampleResponse, 'Response Example', 'fa-arrow-left', 'res');

        if (!html)
            html = `<div style="color:var(--text-3);font-size:12px;padding:20px;">No documentation fields defined for this API.</div>`;

        container.innerHTML = html;

        // Wire up collapsible section headers
        container.querySelectorAll('.doc-section-header').forEach(h => {
            h.addEventListener('click', () => {
                h.classList.toggle('collapsed');
                const body = h.nextElementSibling;
                if (body)
                    body.style.display = h.classList.contains('collapsed') ? 'none' : '';
            });
        });
    }

    function renderFieldSection(title, icon, fields, filterAuth = false, nested = false) {
        const rows = fields.map(f => renderFieldRow(f, 0, nested)).join('');
        return `
    <div class="doc-section doc-block">
        <div class="doc-section-header">
            <i class="fas ${icon} sec-icon"></i>
            ${U.esc(title)}
            <span class="sec-count">${fields.length}</span>
            <i class="fas fa-chevron-down toggle-icon" style="margin-left:auto"></i>
        </div>
        <div>
            <table class="data-table">
                <thead>
                    <tr>
                        <th style="width:22%">Name</th>
                        <th style="width:15%">Type</th>
                        <th style="width:12%">Required</th>
                        <th style="width:51%">Description</th>
                        ${nested ? '<th style="width:5%"></th>' : ''}
                    </tr>
                </thead>
                <tbody id="tbody-${U.esc(title).replace(/\s/g, '-')}">
                    ${rows}
                </tbody>
            </table>
        </div>
    </div>`;
    }

    function renderFieldRow(field, depth, allowNested) {
        if (!field)
            return '';
        const pad = depth * 20;
        const hasNested = allowNested && field.innerFieldMeta && field.innerFieldMeta.length > 0;
        const rowId = 'fr-' + Math.random().toString(36).substr(2, 8);

        let row = `<tr class="field-row ${hasNested ? 'expandable' : ''}" data-row="${rowId}">
        <td style="padding-left:${12 + pad}px">
            ${hasNested ? `<span class="field-expand-btn" onclick="toggleFieldNested('${rowId}')"><i class="fas fa-chevron-right"></i></span>` : '<span style="display:inline-block;width:24px"></span>'}
            <code>${U.esc(field.name || '')}</code>
        </td>
        <td><span class="type-tag">${U.esc(field.type || '')}</span></td>
        <td><span class="req-badge ${field.required ? 'required' : 'optional'}">${field.required ? 'Req' : 'Opt'}</span></td>
        <td style="color:var(--text-2);font-size:12px">
                    ${(field.description ? U.esc(field.description).replace(/\n/g, '<br>'): '-')}
         </td>
    </tr>`;

        if (hasNested) {
            row += `<tr id="nested-${rowId}" style="display:none">
            <td colspan="4" style="padding:0">
                <table class="data-table nested-fields">
                    <tbody>
                        ${field.innerFieldMeta.map(f => renderFieldRow(f, depth + 1, true)).join('')}
                    </tbody>
                </table>
            </td>
        </tr>`;
        }
        return row;
    }
    window.toggleFieldNested = function (rowId) {
        const nested = document.getElementById(`nested-${rowId}`);
        const btn = document.querySelector(`[data-row="${rowId}"] .field-expand-btn`);
        if (!nested)
            return;
        const isHidden = nested.style.display === 'none';
        nested.style.display = isHidden ? '' : 'none';
        if (btn) {
            btn.classList.toggle('open', isHidden);
            btn.querySelector('i').className = isHidden ? 'fas fa-chevron-down' : 'fas fa-chevron-right';
        }
    };

    function renderFilterSection(filters) {
        const rows = filters.map(f => `
            <tr>
                <td><code>${U.esc(f.name || '')}</code></td>
                <td><span class="type-tag">${U.esc(f.type || '')}</span></td>
                <td style="color:var(--text-2);font-size:12px">${U.esc(f.description || '')}</td>
            </tr>
        `).join('');
        return `
        <div class="doc-section doc-block">
            <div class="doc-section-header">
                <i class="fas fa-filter sec-icon"></i>
                Supported Filters
                <span class="sec-count">${filters.length}</span>
                <i class="fas fa-chevron-down toggle-icon" style="margin-left:auto"></i>
            </div>
            <div>
                <table class="data-table">
                    <thead>
                        <tr>
                            <th style="width:25%">Filter</th>
                            <th style="width:20%">Type</th>
                            <th style="width:55%">Description</th>
                        </tr>
                    </thead>
                    <tbody>${rows}</tbody>
                </table>
            </div>
        </div>`;
    }

    // ---- Response Codes section (e.g. 200 OK, 400 Bad Request, 401 Unauthorized...) ----
    function renderResponseCodesSection(codes) {
        const rows = codes.map(c => `
            <tr>
                <td><span class="status-pill ${statusClass(c.code)}">${U.esc(String(c.code || ''))}</span></td>
                <td style="color:var(--text-2);font-size:12px">${(c.description ? U.esc(c.description).replace(/\n/g, '<br>'): '-')}</td>
            </tr>
        `).join('');
        return `
        <div class="doc-section doc-block">
            <div class="doc-section-header">
                <i class="fas fa-list-check sec-icon"></i>
                Response Codes
                <span class="sec-count">${codes.length}</span>
                <i class="fas fa-chevron-down toggle-icon" style="margin-left:auto"></i>
            </div>
            <div>
                <table class="data-table">
                    <thead>
                        <tr>
                            <th style="width:20%">Code</th>
                            <th style="width:80%">Response Description</th>
                        </tr>
                    </thead>
                    <tbody>${rows}</tbody>
                </table>
            </div>
        </div>`;
    }

    function statusClass(code) {
        const n = parseInt(code, 10);
        if (n >= 200 && n < 300) return 'status-2xx';
        if (n >= 300 && n < 400) return 'status-3xx';
        if (n >= 400 && n < 500) return 'status-4xx';
        if (n >= 500) return 'status-5xx';
        return '';
    }

    // ---- Example Request / Example Response (shared renderer) ----
    function renderExampleSection(example, title = 'Example', icon = 'fa-code', kind = 'req') {
        const formatted = tryFormatJson(example);
        return `
        <div class="example-block doc-block">
            <div class="example-toolbar">
                <span>
                    <i class="fas ${icon}" style="color:var(--accent);margin-right:5px"></i>
                    ${U.esc(title)}
                </span>

               <button class="example-copy-btn">
                   <i class="fas fa-copy"></i> Copy
               </button>
            </div>

            <pre class="example-code">${U.esc(formatted)}</pre>
        </div>`;
    }
//    function renderExampleSection(example, title = 'Example Request', icon = 'fa-code', kind = 'req') {
//        const formatted = tryFormatJson(example);
//        return `
//        <div class="example-block doc-block" data-kind="${kind}">
//            <div class="example-toolbar">
//                <span><i class="fas ${icon}" style="color:var(--accent);margin-right:5px"></i> ${U.esc(title)}</span>
//                <button class="example-copy-btn" onclick="RealmUtils.copy(${JSON.stringify(formatted)}, '${kind === 'res' ? 'Response' : 'Example'}')">
//                    <i class="fas fa-copy"></i> Copy
//                </button>
//            </div>
//            <pre class="example-code">${U.esc(formatted)}</pre>
//        </div>`;
//    }

    function tryFormatJson(str) {
        try {
            return JSON.stringify(JSON.parse(str), null, 2);
        } catch (e) {
            return str;
        }
    }

    // ---- Tab Switching ----
    function setupTabSwitching() {
        document.querySelectorAll('.ws-tab').forEach(tab => {
            tab.addEventListener('click', () => {
                const t = tab.dataset.tab;
                switchTab(t);
                if (t === 'test' && selectedApi && typeof window.ApiTester !== 'undefined') {
                    window.ApiTester.render(selectedApi);
                }
            });
        });
    }

   document.addEventListener('click', function (e) {
       const btn = e.target.closest('.example-copy-btn');
       if (!btn) return;

       const block = btn.closest('.example-block');
       const text = block.querySelector('.example-code').textContent;

       navigator.clipboard.writeText(text)
           .then(() => U.toast('Copied to clipboard'))
           .catch(() => U.toast('Failed to copy'));
   });

    function switchTab(tabId) {
        document.querySelectorAll('.ws-tab').forEach(t => {
            t.classList.toggle('active', t.dataset.tab === tabId);
        });
        ['docs', 'test'].forEach(id => {
            const el = document.getElementById(`tab-${id}`);
            if (el)
                el.style.display = id === tabId ? '' : 'none';
        });
    }

    // ---- Filter & Search Setup ----
    function setupFilters() {
        document.querySelectorAll('.filter-badge').forEach(b => {
            b.addEventListener('click', () => {
                document.querySelectorAll('.filter-badge').forEach(x => x.classList.remove('active'));
                b.classList.add('active');
                currentMethod = b.dataset.method;
                renderGroups();
            });
        });
    }

    function setupSearch() {
        const inp = document.getElementById('globalSearch');
        if (!inp)
            return;
        inp.addEventListener('input', () => {
            currentSearch = inp.value;
            renderGroups();
        });
    }

    // Expose for tester
    window.DocsPage = {getSelectedApi: () => selectedApi};

})();









///* ============================================================
// api-docs.js — API Documentation page logic
// ============================================================ */
//
//(function () {
//    const U = window.RealmUtils;
//
//    let allApis = [];
//    let selectedApi = null;
//    let currentMethod = 'ALL';
//    let currentSearch = '';
//
//    // ---- Init ----
//    document.addEventListener('DOMContentLoaded', () => {
//        loadApis();
//        setupFilters();
//        setupSearch();
//        setupTabSwitching();
//    });
//
//    // ---- Load APIs ----
//    async function loadApis() {
//        try {
//            const r = await fetch('./docs/data');
//            if (!r.ok)
//                throw new Error(r.status);
//            allApis = await r.json();
//            renderGroups();
//            updateStats();
//        } catch (e) {
//            document.getElementById('apiGroups').innerHTML =
//                    `<div class="sidebar-loading" style="color:var(--red)"><i class="fas fa-exclamation-circle"></i><span>Failed to load APIs</span></div>`;
//        }
//    }
//
//    // ---- Stats on empty state ----
//    function updateStats() {
//        const methods = new Set(allApis.map(a => a.method));
//        const groups = U.groupApis(allApis);
//        document.getElementById('statApiCount').textContent = allApis.length;
//        document.getElementById('statGroupCount').textContent = Object.keys(groups).length;
//        document.getElementById('statMethodCount').textContent = methods.size;
//    }
//
//    // ---- Render Sidebar Groups ----
//    function renderGroups() {
//        const search = currentSearch.toLowerCase();
//        let apis = allApis;
//
//        // Method filter
//        if (currentMethod !== 'ALL') {
//            apis = apis.filter(a => (a.method || '').toUpperCase() === currentMethod);
//        }
//
//        // Search filter
//        if (search) {
//            apis = apis.filter(a =>
//                (a.name || '').toLowerCase().includes(search) ||
//                        (a.reqCode || '').toLowerCase().includes(search) ||
//                        (a.description || '').toLowerCase().includes(search)
//            );
//        }
//
//        const groups = U.groupApis(apis);
//        const container = document.getElementById('apiGroups');
//
//        if (Object.keys(groups).length === 0) {
//            container.innerHTML = `<div class="sidebar-loading" style="color:var(--text-3)"><i class="fas fa-search"></i><span>No APIs match</span></div>`;
//            return;
//        }
//
//        container.innerHTML = Object.entries(groups).map(([name, items]) => `
//            <div class="api-group" data-group="${U.esc(name)}">
//                <div class="group-header" onclick="toggleGroup('${U.esc(name)}')">
//                    <div class="group-icon"><i class="fas fa-layer-group"></i></div>
//                    <span class="group-name">${U.esc(name)}</span>
//                    <span class="group-count">${items.length}</span>
//                    <i class="fas fa-chevron-down group-chevron"></i>
//                </div>
//                <div class="group-items">
//                    ${items.map(api => {
//                const mc = U.methodClass(api.method);
//                const isActive = selectedApi && selectedApi.reqCode === api.reqCode;
//                return `
//                        <div class="api-item ${isActive ? 'active' : ''}"
//                             data-reqcode="${U.esc(api.reqCode || '')}"
//                             onclick="selectApi('${U.esc(api.reqCode || '')}')">
//                            <div class="api-item-content">
//                                <div class="api-item-header">
//                                    <span class="method-pill ${mc}">${U.esc(api.method || 'GET')}</span>
//                                    <span class="api-item-name">${U.esc(api.name || 'Unnamed')}</span>
//                                </div>
//                                <span class="api-item-code">${U.esc(api.reqCode || '')}</span>
//                            </div>
//                        </div>`;
//            }).join('')}
//                </div>
//            </div>
//        `).join('');
//    }
//
//    // ---- Toggle Group Collapse ----
//    window.toggleGroup = function (name) {
//        const el = document.querySelector(`.api-group[data-group="${name}"]`);
//        if (el)
//            el.classList.toggle('collapsed');
//    };
//
//    // ---- Select API ----
//    window.selectApi = function (reqCode) {
//        if (!reqCode)
//            return;
//        selectedApi = allApis.find(a => a.reqCode === reqCode);
//        if (!selectedApi)
//            return;
//
//        // Update sidebar active state
//        document.querySelectorAll('.api-item').forEach(el => {
//            el.classList.toggle('active', el.dataset.reqcode === reqCode);
//        });
//
//        // Show workspace
//        document.getElementById('contentEmpty').style.display = 'none';
//        document.getElementById('apiWorkspace').style.display = 'flex';
//
//        // Fill workspace header
//        const mc = U.methodClass(selectedApi.method);
//        document.getElementById('wsMethod').textContent = selectedApi.method || 'GET';
//        document.getElementById('wsMethod').className = `ws-method ${mc}`;
//        document.getElementById('wsName').textContent = selectedApi.name || 'Unnamed';
//        document.getElementById('wsCode').textContent = selectedApi.reqCode || '';
//        document.getElementById('wsUrl').textContent = selectedApi.url || '';
////        document.getElementById('wsDesc').textContent = selectedApi.description || '';
//        document.getElementById('wsDesc').innerHTML = (selectedApi.description || '').replace(/\n/g, '<br>');
//
//        // Show more / less toggle for long descriptions
//        const descEl = document.getElementById('wsDesc');
//        const toggleEl = document.getElementById('wsDescToggle');
//        descEl.classList.remove('expanded');
//        toggleEl.textContent = 'Show more';
//        // wait a tick for layout, then check overflow
//        requestAnimationFrame(() => {
//            if (descEl.scrollHeight > descEl.clientHeight + 2) {
//                toggleEl.classList.add('show');
//            } else {
//                toggleEl.classList.remove('show');
//            }
//        });
//        toggleEl.onclick = () => {
//            const expanded = descEl.classList.toggle('expanded');
//            toggleEl.textContent = expanded ? 'Show less' : 'Show more';
//        };
//        // Switch to docs tab by default
//        switchTab('docs');
//        renderDocs(selectedApi);
//    };
//
//    // ---- Render Documentation ----
//    function renderDocs(api) {
//        const container = document.getElementById('docsContent');
//        let html = '';
//
//        // Headers
//        if (api.headers && api.headers.length)
//            html += renderFieldSection('Headers', 'fa-envelope', api.headers, true);
//
//        // Path Variables
//        if (api.pathVariables && api.pathVariables.length)
//            html += renderFieldSection('Path Variables', 'fa-link', api.pathVariables, false);
//
//        // Query Params
//        if (api.queryParams && api.queryParams.length)
//            html += renderFieldSection('Query Parameters', 'fa-search', api.queryParams, false);
//
//        // Request Body
//        if (api.requestBody && api.requestBody.length)
//            html += renderFieldSection('Request Body', 'fa-code', api.requestBody, false, true);
//
//        // Filters
//        if (api.filterInfos && api.filterInfos.length)
//            html += renderFilterSection(api.filterInfos);
//
//        // Additional Info
//        if (api.additionalInfo)
//            html += `<div class="doc-section" style="padding:12px 14px;color:var(--text-2);font-size:12px;line-height:1.7;">${U.esc(api.additionalInfo)}</div>`;
//
//        // Example Request
//        if (api.exampleRequest)
//            html += renderExampleSection(api.exampleRequest);
//
//        if (!html)
//            html = `<div style="color:var(--text-3);font-size:12px;padding:20px;">No documentation fields defined for this API.</div>`;
//
//        container.innerHTML = html;
//
//        // Wire up collapsible section headers
//        container.querySelectorAll('.doc-section-header').forEach(h => {
//            h.addEventListener('click', () => {
//                h.classList.toggle('collapsed');
//                const body = h.nextElementSibling;
//                if (body)
//                    body.style.display = h.classList.contains('collapsed') ? 'none' : '';
//            });
//        });
//    }
//
//    function renderFieldSection(title, icon, fields, filterAuth = false, nested = false) {
//        // Removed Size column header entirely
//        const rows = fields.map(f => renderFieldRow(f, 0, nested)).join('');
//        return `
//    <div class="doc-section doc-block">
//        <div class="doc-section-header">
//            <i class="fas ${icon} sec-icon"></i>
//            ${U.esc(title)}
//            <span class="sec-count">${fields.length}</span>
//            <i class="fas fa-chevron-down toggle-icon" style="margin-left:auto"></i>
//        </div>
//        <div>
//            <table class="data-table">
//                <thead>
//                    <tr>
//                        <th style="width:22%">Name</th>
//                        <th style="width:15%">Type</th>
//                        <th style="width:12%">Required</th>
//                        <th style="width:51%">Description</th>
//                        ${nested ? '<th style="width:5%"></th>' : ''}
//                    </tr>
//                </thead>
//                <tbody id="tbody-${U.esc(title).replace(/\s/g, '-')}">
//                    ${rows}
//                </tbody>
//            </table>
//        </div>
//    </div>`;
//    }
//
//    function renderFieldRow(field, depth, allowNested) {
//        if (!field)
//            return '';
//        const pad = depth * 20;
//        const hasNested = allowNested && field.innerFieldMeta && field.innerFieldMeta.length > 0;
//        const rowId = 'fr-' + Math.random().toString(36).substr(2, 8);
//
//        let row = `<tr class="field-row ${hasNested ? 'expandable' : ''}" data-row="${rowId}">
//        <td style="padding-left:${12 + pad}px">
//            ${hasNested ? `<span class="field-expand-btn" onclick="toggleFieldNested('${rowId}')"><i class="fas fa-chevron-right"></i></span>` : '<span style="display:inline-block;width:24px"></span>'}
//            <code>${U.esc(field.name || '')}</code>
//        </td>
//        <td><span class="type-tag">${U.esc(field.type || '')}</span></td>
//        <td><span class="req-badge ${field.required ? 'required' : 'optional'}">${field.required ? 'Req' : 'Opt'}</span></td>
//        <td style="color:var(--text-2);font-size:12px">
//                    ${(field.description ? U.esc(field.description).replace(/\n/g, '<br>'): '-')}
//         </td>
//    </tr>`;
//
//        if (hasNested) {
//            row += `<tr id="nested-${rowId}" style="display:none">
//            <td colspan="4" style="padding:0">   <!-- colspan changed from 5 to 4 -->
//                <table class="data-table nested-fields">
//                    <tbody>
//                        ${field.innerFieldMeta.map(f => renderFieldRow(f, depth + 1, true)).join('')}
//                    </tbody>
//                </table>
//            </td>
//        </tr>`;
//        }
//        return row;
//    }
//    window.toggleFieldNested = function (rowId) {
//        const nested = document.getElementById(`nested-${rowId}`);
//        const btn = document.querySelector(`[data-row="${rowId}"] .field-expand-btn`);
//        if (!nested)
//            return;
//        const isHidden = nested.style.display === 'none';
//        nested.style.display = isHidden ? '' : 'none';
//        if (btn) {
//            btn.classList.toggle('open', isHidden);
//            btn.querySelector('i').className = isHidden ? 'fas fa-chevron-down' : 'fas fa-chevron-right';
//        }
//    };
//
//    function renderFilterSection(filters) {
//        const rows = filters.map(f => `
//            <tr>
//                <td><code>${U.esc(f.name || '')}</code></td>
//                <td><span class="type-tag">${U.esc(f.type || '')}</span></td>
//                <td style="color:var(--text-2);font-size:12px">${U.esc(f.description || '')}</td>
//            </tr>
//        `).join('');
//        return `
//        <div class="doc-section doc-block">
//            <div class="doc-section-header">
//                <i class="fas fa-filter sec-icon"></i>
//                Supported Filters
//                <span class="sec-count">${filters.length}</span>
//                <i class="fas fa-chevron-down toggle-icon" style="margin-left:auto"></i>
//            </div>
//            <div>
//                <table class="data-table">
//                    <thead>
//                        <tr>
//                            <th style="width:25%">Filter</th>
//                            <th style="width:20%">Type</th>
//                            <th style="width:55%">Description</th>
//                        </tr>
//                    </thead>
//                    <tbody>${rows}</tbody>
//                </table>
//            </div>
//        </div>`;
//    }
//
//    function renderExampleSection(example) {
//        const formatted = tryFormatJson(example);
//        return `
//        <div class="example-block doc-block">
//            <div class="example-toolbar">
//                <span><i class="fas fa-code" style="color:var(--accent);margin-right:5px"></i> Example Request</span>
//                <button class="example-copy-btn" onclick="RealmUtils.copy(${JSON.stringify(formatted)}, 'Example')">
//                    <i class="fas fa-copy"></i> Copy
//                </button>
//            </div>
//            <pre class="example-code">${U.esc(formatted)}</pre>
//        </div>`;
//    }
//
//    function tryFormatJson(str) {
//        try {
//            return JSON.stringify(JSON.parse(str), null, 2);
//        } catch (e) {
//            return str;
//        }
//    }
//
//    // ---- Tab Switching ----
//    function setupTabSwitching() {
//        document.querySelectorAll('.ws-tab').forEach(tab => {
//            tab.addEventListener('click', () => {
//                const t = tab.dataset.tab;
//                switchTab(t);
//                if (t === 'test' && selectedApi && typeof window.ApiTester !== 'undefined') {
//                    window.ApiTester.render(selectedApi);
//                }
//            });
//        });
//    }
//
//    function switchTab(tabId) {
//        document.querySelectorAll('.ws-tab').forEach(t => {
//            t.classList.toggle('active', t.dataset.tab === tabId);
//        });
//        ['docs', 'test'].forEach(id => {
//            const el = document.getElementById(`tab-${id}`);
//            if (el)
//                el.style.display = id === tabId ? '' : 'none';
//        });
//    }
//
//    // ---- Filter & Search Setup ----
//    function setupFilters() {
//        document.querySelectorAll('.filter-badge').forEach(b => {
//            b.addEventListener('click', () => {
//                document.querySelectorAll('.filter-badge').forEach(x => x.classList.remove('active'));
//                b.classList.add('active');
//                currentMethod = b.dataset.method;
//                renderGroups();
//            });
//        });
//    }
//
//    function setupSearch() {
//        const inp = document.getElementById('globalSearch');
//        if (!inp)
//            return;
//        inp.addEventListener('input', () => {
//            currentSearch = inp.value;
//            renderGroups();
//        });
//    }
//
//    // Expose for tester
//    window.DocsPage = {getSelectedApi: () => selectedApi};
//
//})();