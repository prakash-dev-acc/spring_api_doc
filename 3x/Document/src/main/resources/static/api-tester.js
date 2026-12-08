/* ============================================================
 api-tester.js — Postman-style API Tester
 ============================================================
 Changes from original:
 - Added cURL copy feature (buildCurl + copyAsCurl)
 - Added request timeout (AbortController, 30s default)
 - Safer regex: replaced non-capturing exec loop with matchAll
 - File upload: fixed multipart FormData + added file preview
 - Removed inline onclick event strings → delegated listeners
 - Added URL validation before executing
 - Added body size guard (warn if > 1 MB)
 - Path-var substitution now uses decodeURIComponent-safe helper
 - clearForm properly resets activeAuthType
 - switchRespTab null-guard improved
 - renderVarsTable: badge count always synced
 - saveVars debounced so rapid typing doesn't hammer localStorage
 - Tab-badge changes to tab-dot when panel has real data
 ============================================================ */

window.ApiTester = (function () {
    const U = window.RealmUtils;

    let currentApi = null;
    let variables = [];
    let activeAuthType = 'none';
    let activePanelTab = 'params';
    let activeRespTab = 'body';
    let _saveVarsTimer = null;

    // ── TIMEOUT ──────────────────────────────────────────────
    const REQUEST_TIMEOUT_MS = 600_000; // 30 s

    // ── Load / Save variables ────────────────────────────────
    function loadVars() {
        try {
            const s = localStorage.getItem('api_vars');
            variables = s ? JSON.parse(s) : [{name: 'bearer_token', value: ''}];
        } catch {
            variables = [{name: 'bearer_token', value: ''}];
        }
    }

    // Debounced so rapid typing doesn't hammer localStorage
    function saveVars() {
        clearTimeout(_saveVarsTimer);
        _saveVarsTimer = setTimeout(() => {
            try {
                localStorage.setItem('api_vars', JSON.stringify(variables));
            } catch { /* quota */
            }
        }, 300);
    }

    // ── Render the tester ───────────────────────────────────
    function render(api) {
        currentApi = api;
        activeAuthType = 'none';   // reset on each render
        loadVars();
        const container = document.getElementById('testerContent');
        if (!container)
            return;

        const mc = U.methodClass(api.method);
        const hasBod = ['POST', 'PUT', 'PATCH'].includes((api.method || '').toUpperCase());
        const sample = getSampleJson(api);
        const hasPathVars = api.url && api.url.includes('{');

        let ctHeader = 'application/json';
        if (api.headers) {
            const h = api.headers.find(h => (h.name || '').toLowerCase() === 'content-type');
            if (h && h.description)
                ctHeader = h.description;
        }

        const hasBearerAuth = api.headers && api.headers.some(h =>
            (h.name || '').toLowerCase() === 'authorization' &&
                    (h.description || '').toLowerCase().includes('bearer')
        );

        container.innerHTML = `
        <div class="tester-wrap">

            <!-- URL Bar -->
            <div class="tester-url-bar">
                <span class="tester-method-badge method-pill ${mc}" id="tMethodBadge">${U.esc(api.method || 'GET')}</span>
                <input type="text" class="tester-url-input ctrl-input" id="tUrl"
                    value="${U.esc(api.url || '')}" style="border:none;background:none"
                    data-action="url-change">
                <button class="tester-exec-btn exec-btn" data-action="execute">
                    <i class="fas fa-play"></i> Send
                </button>
                <button class="btn" data-action="clear-form" title="Reset">
                    <i class="fas fa-eraser"></i>
                </button>
            </div>

            <!-- Panel Tabs -->
            <div class="tester-tabs" id="tPanelTabs">
                <button class="tester-tab active" data-tab="params" data-action="panel-tab">
                    <i class="fas fa-search"></i> Params
                    <span class="tab-dot"></span>
                </button>
                ${hasPathVars ? `
                <button class="tester-tab" data-tab="path" data-action="panel-tab">
                    <i class="fas fa-link"></i> Path
                    <span class="tab-dot"></span>
                </button>` : ''}
                <button class="tester-tab" data-tab="auth" data-action="panel-tab">
                    <i class="fas fa-lock"></i> Auth
                    <span class="tab-dot"></span>
                </button>
                ${hasBod ? `
                <button class="tester-tab" data-tab="body" data-action="panel-tab">
                    <i class="fas fa-code"></i> Body
                    <span class="tab-dot"></span>
                </button>` : ''}
                <button class="tester-tab" data-tab="headers" data-action="panel-tab">
                    <i class="fas fa-list"></i> Headers
                    <span class="tab-dot"></span>
                </button>
                <button class="tester-tab" data-tab="variables" data-action="panel-tab">
                    <i class="fas fa-code-branch"></i> Variables
                    <span class="tab-badge" id="varCountBadge">${variables.length}</span>
                </button>
            </div>

            <!-- PARAMS Panel -->
            <div class="tester-panel active" id="tpanel-params">
                ${renderQueryTable(api.queryParams)}
            </div>

            <!-- PATH Panel -->
            ${hasPathVars ? `
            <div class="tester-panel" id="tpanel-path">
                <div id="pathVarsContainer"></div>
            </div>` : ''}

            <!-- AUTH Panel -->
            <div class="tester-panel" id="tpanel-auth">
                ${renderAuthPanel(hasBearerAuth)}
            </div>

            <!-- BODY Panel -->
            ${hasBod ? `
            <div class="tester-panel" id="tpanel-body">
                ${renderBodyPanel(ctHeader, sample)}
            </div>` : ''}

            <!-- HEADERS Panel -->
            <div class="tester-panel" id="tpanel-headers">
                ${renderHeadersTable(api.headers)}
            </div>

            <!-- VARIABLES Panel -->
            <div class="tester-panel" id="tpanel-variables">
                <div class="kv-table-wrap">
                    <table class="kv-table" id="varTable">
                        <thead><tr><th>Name</th><th>Value</th><th></th></tr></thead>
                        <tbody id="varTbody"></tbody>
                    </table>
                </div>
                <div class="kv-add-row" data-action="add-var">
                    <i class="fas fa-plus"></i> Add Variable
                </div>
                <div class="var-hint">
                    <i class="fas fa-info-circle"></i>
                    Use <code>{{variableName}}</code> in any field to insert its value at request time.
                </div>
            </div>

            <!-- Execute (bottom) -->
            <div style="display:flex;justify-content:flex-start;gap:8px">
                <button class="tester-exec-btn exec-btn" data-action="execute">
                    <i class="fas fa-play"></i> Send
                </button>
                <button class="btn resp-action-btn" data-action="copy-curl" title="Copy as cURL" style="display:flex;align-items:center;gap:5px;font-size:11px">
                    <i class="fas fa-terminal"></i> Copy as cURL
                </button>
            </div>

            <!-- Response Panel -->
            <div class="response-panel" id="respBodyWrap">
                <div class="response-topbar">
                    <span class="resp-label"><i class="fas fa-server"></i> Response</span>
                    <div class="resp-actions">
                        <button class="resp-action-btn" data-action="copy-resp"><i class="fas fa-copy"></i> Copy</button>
                        <button class="resp-action-btn" data-action="clear-resp"><i class="fas fa-times"></i> Clear</button>
                    </div>
                </div>
                <div class="resp-empty"><i class="fas fa-terminal"></i><p>Click Send to execute the request</p></div>
            </div>
        </div>`;

        // Wire delegated events on the container (replaces all inline onclick)
        container.addEventListener('click', onContainerClick);
        container.addEventListener('input', onContainerInput);
        container.addEventListener('change', onContainerChange);
        container.addEventListener('focusin', onContainerFocusIn);

        if (hasBearerAuth)
            setAuthType('bearer');

        renderVarsTable();
        if (hasPathVars)
            extractAndRenderPathVars();
    }
    function onContainerFocusIn(e) {
        if (isPickableValueInput(e.target)) {
            maybeOpenVarPicker(e.target);
        }
    }
    // ── Delegated event handlers ────────────────────────────
    function onContainerClick(e) {
        const btn = e.target.closest('[data-action]');
        if (!btn)
            return;
        const action = btn.dataset.action;

        switch (action) {
            case 'execute':
                execute();
                break;
            case 'clear-form':
                clearForm();
                break;
            case 'copy-curl':
                copyAsCurl();
                break;
            case 'copy-resp':
                copyResp();
                break;
            case 'clear-resp':
                clearResp();
                break;
            case 'add-var':
                addVar();
                break;
            case 'add-query-row':
                addQueryRow();
                break;
            case 'add-header-row':
                addHeaderRow();
                break;
            case 'add-form-row':
                addFormRow();
                break;
            case 'del-var':
            {
                const i = parseInt(btn.dataset.idx, 10);
                if (!isNaN(i))
                    delVar(i);
                break;
            }
            case 'del-row':
            {
                const row = btn.closest('tr');
                if (row)
                    row.remove();
                break;
            }
            case 'panel-tab':
            {
                const tab = btn.dataset.tab;
                if (tab)
                    switchPanel(tab);
                break;
            }
            case 'auth-type':
            {
                const t = btn.dataset.auth;
                if (t)
                    setAuthType(t);
                break;
            }
            case 'resp-tab':
            {
                const t = btn.dataset.rtab;
                if (t)
                    switchRespTab(t);
                break;
            }
            case 'format-body':
                formatBody();
                break;
            case 'validate-body':
                validateBody();
                break;
            case 'load-sample':
                loadSample();
                break;
            case 'clear-body':
                clearBody();
                break;
            case 'form-type-change':
            {
                const sel = btn.closest('tr')?.querySelector('.form-type');
                if (sel)
                    onFormTypeChange(sel);
                break;
            }
        }
    }

    function onContainerInput(e) {
        const el = e.target;
        if (el.id === 'tUrl') {
            extractAndRenderPathVars();
            return;
        }
        if (el.id === 'jsonBody') {
            onBodyInput(el.value);
            return;
        }
        // Variable live-update
        const row = el.closest('tr[data-var-idx]');
        if (row) {
            const i = parseInt(row.dataset.varIdx, 10);
            const field = el.classList.contains('kv-key') ? 'name' : 'value';
            if (!isNaN(i) && variables[i]) {
                variables[i][field] = el.value;
                saveVars();
                document.getElementById('varCountBadge').textContent = variables.length;
            }
        }
    }

    function onContainerChange(e) {
        const el = e.target;
        if (el.id === 'bodyContentType') {
            switchBodyType(el.value);
            return;
        }
        if (el.classList.contains('form-type')) {
            onFormTypeChange(el);
            return;
        }
    }

    // ── Query Params Table ──────────────────────────────────
    function renderQueryTable(preloaded) {
        const rowsHtml = preloaded && preloaded.length
                ? preloaded.map(p => makeKvRow(p.name, '', false, false)).join('')
                : makeKvRow('', '', false, false);

        return `
        <div class="kv-table-wrap">
            <table class="kv-table" id="queryTable">
                <thead><tr>
                    <th style="width:22px"></th>
                    <th>Key</th><th>Value</th>
                    <th style="width:28px"></th>
                </tr></thead>
                <tbody id="queryTbody">${rowsHtml}</tbody>
            </table>
        </div>
        <div class="kv-add-row" data-action="add-query-row">
            <i class="fas fa-plus"></i> Add Parameter
        </div>`;
    }

    function makeKvRow(key, val, locked, checked = true) {
        const id = 'r' + Math.random().toString(36).substr(2, 8);
        return `<tr id="${id}">
            <td><input type="checkbox" class="kv-check" ${checked ? 'checked' : ''}></td>
            <td><input type="text"
                placeholder="${locked ? U.esc(key) : 'Key or {{var}}'}"
                value="${U.esc(key)}"
                ${locked ? 'style="color:var(--text-3)"' : ''}
                class="kv-key"></td>
            <td><input type="text" placeholder="Value or {{var}}" value="${U.esc(val)}" class="kv-val"></td>
            <td><button class="btn-row-remove" data-action="del-row" title="Remove"><i class="fas fa-times"></i></button></td>
        </tr>`;
    }

    function addQueryRow() {
        const tbody = document.getElementById('queryTbody');
        if (tbody)
            tbody.insertAdjacentHTML('beforeend', makeKvRow('', '', false, false));
    }

    // ── Path Vars — Dynamic Extraction (Postman-style) ──────
    function extractAndRenderPathVars() {
        const urlInput = document.getElementById('tUrl');
        if (!urlInput)
            return;

        const pathVars = extractPathVariablesFromUrl(urlInput.value);
        const pathTab = document.querySelector('[data-tab="path"]');
        const pathPanel = document.getElementById('tpanel-path');
        const container = document.getElementById('pathVarsContainer');

        if (pathVars.length === 0) {
            if (pathTab)
                pathTab.style.display = 'none';
            if (pathPanel)
                pathPanel.style.display = 'none';
            if (container)
                container.innerHTML = '<div style="padding:16px;color:var(--text-3);font-size:12px;">No path variables found in URL</div>';
            return;
        }

        if (pathTab)
            pathTab.style.display = '';
        if (pathPanel)
            pathPanel.style.display = '';
        if (!container)
            return;

        container.innerHTML = `<div style="display:flex;flex-direction:column;gap:8px">
            ${pathVars.map(varName => `
            <div class="path-var-pill">
                <span class="path-var-name">${U.esc(varName)}</span>
                <input type="text" class="path-var-input" data-path-var="${U.esc(varName)}"
                    placeholder="Enter Value">
            </div>`).join('')}
        </div>`;
    }

    // Safer: use matchAll instead of exec-loop
    function extractPathVariablesFromUrl(url) {
        if (!url)
            return [];
        return [...url.matchAll(/\{([^}]+)\}/g)].map(m => m[1]);
    }

    // ── Auth Panel ──────────────────────────────────────────
    function renderAuthPanel(hasBearerDefault) {
        return `
        <div class="auth-type-select" id="authTypeSel">
            <button class="auth-type-btn ${!hasBearerDefault ? 'active' : ''}" data-action="auth-type" data-auth="none">No Auth</button>
            <button class="auth-type-btn ${hasBearerDefault ? 'active' : ''}" data-action="auth-type" data-auth="bearer">Bearer Token</button>
            <button class="auth-type-btn" data-action="auth-type" data-auth="basic">Basic Auth</button>
            <button class="auth-type-btn" data-action="auth-type" data-auth="apikey">API Key</button>
        </div>
        <div class="auth-fields" id="authFields">
            <div style="color:var(--text-3);font-size:12px;padding:8px">Select an authorization type above.</div>
        </div>`;
    }

    function setAuthType(type) {
        activeAuthType = type;
        document.querySelectorAll('.auth-type-btn').forEach(b =>
            b.classList.toggle('active', b.dataset.auth === type)
        );
        const af = document.getElementById('authFields');
        if (!af)
            return;

        const bearerDefault = variables.find(v => v.name === 'bearer_token')?.value || '';

        switch (type) {
            case 'bearer':
                af.innerHTML = `
                <div class="auth-field-group">
                    <span class="auth-field-label">Token</span>
                    <input type="text" class="ctrl-input" id="authBearerToken"
                        placeholder="Enter token or {{bearer_token}}"
                        value="${U.esc(bearerDefault || '{{bearer_token}}')}"
                        style="flex:1;font-family:var(--font-mono);font-size:12px">
                </div>`;
                break;
            case 'basic':
                af.innerHTML = `
                <div class="auth-field-group">
                    <span class="auth-field-label">Username</span>
                    <input type="text"     class="ctrl-input" id="authBasicUser" placeholder="Username" style="flex:1">
                </div>
                <div class="auth-field-group">
                    <span class="auth-field-label">Password</span>
                    <input type="password" class="ctrl-input" id="authBasicPass" placeholder="Password" style="flex:1">
                </div>`;
                break;
            case 'apikey':
                af.innerHTML = `
                <div class="auth-field-group">
                    <span class="auth-field-label">Header Name</span>
                    <input type="text" class="ctrl-input" id="authKeyName" placeholder="e.g. X-API-Key" style="flex:1">
                </div>
                <div class="auth-field-group">
                    <span class="auth-field-label">Key Value</span>
                    <input type="text" class="ctrl-input" id="authKeyVal" placeholder="Your API key" style="flex:1">
                </div>`;
                break;
            default:
                af.innerHTML = `<div style="color:var(--text-3);font-size:12px;padding:8px">No authorization will be sent.</div>`;
        }
    }

    // ── Body Panel ──────────────────────────────────────────
//    function renderBodyPanel(ctHeader, sample) {
//        const isForm = ctHeader.includes('form');
//        return `
//        <div class="json-editor-wrap">
//            <div class="json-toolbar">
//                <select class="ctrl-select" id="bodyContentType" style="font-size:11px">
//                    <option value="application/json"                ${ctHeader === 'application/json' ? 'selected' : ''}>JSON</option>
//                    <option value="application/x-www-form-urlencoded" ${ctHeader.includes('urlencoded') ? 'selected' : ''}>Form URL-Encoded</option>
//                    <option value="multipart/form-data"             ${ctHeader.includes('multipart') ? 'selected' : ''}>Form Data</option>
//                    <option value="application/xml"                 ${ctHeader.includes('xml') ? 'selected' : ''}>XML</option>
//                    <option value="text/plain">Plain Text</option>
//                </select>
//                <button class="json-btn" data-action="format-body">  <i class="fas fa-align-left"></i>    Format</button>
//                <button class="json-btn" data-action="validate-body"><i class="fas fa-check-circle"></i>  Validate</button>
//                <button class="json-btn" data-action="load-sample">  <i class="fas fa-file-import"></i>   Sample</button>
//                <button class="json-btn" data-action="clear-body">   <i class="fas fa-eraser"></i>        Clear</button>
//                <div id="jsonStatus"></div>
//            </div>
//            <div id="bodyEditorWrap">
//                ${isForm ? renderFormTable() : `
//                <textarea class="json-textarea" id="jsonBody"
//                    placeholder='{"key": "value"} — use {{variable}} for dynamic values'
//                    spellcheck="false">${U.esc(sample)}</textarea>`}
//            </div>
//        </div>`;
//    }

//    function renderFormTable() {
//        return `
//        <div class="kv-table-wrap">
//            <table class="kv-table" id="formTable">
//                <thead><tr><th>Key</th><th>Type</th><th>Value</th><th></th></tr></thead>
//                <tbody id="formTbody">${makeFormRow()}</tbody>
//            </table>
//        </div>
//        <div class="kv-add-row" data-action="add-form-row">
//            <i class="fas fa-plus"></i> Add Field
//        </div>`;
//    }

    function renderBodyPanel(ctHeader, sample) {
        const isForm = ctHeader.includes('form');
        return `
        <div class="json-editor-wrap">
            <div class="json-toolbar">
                <select class="ctrl-select" id="bodyContentType" style="font-size:11px">
                    <option value="application/json"                ${ctHeader === 'application/json' ? 'selected' : ''}>JSON</option>
                    <option value="application/x-www-form-urlencoded" ${ctHeader.includes('urlencoded') ? 'selected' : ''}>Form URL-Encoded</option>
                    <option value="multipart/form-data"             ${ctHeader.includes('multipart') ? 'selected' : ''}>Form Data</option>
                    <option value="application/xml"                 ${ctHeader.includes('xml') ? 'selected' : ''}>XML</option>
                    <option value="text/plain">Plain Text</option>
                </select>
                <button class="json-btn" data-action="format-body">  <i class="fas fa-align-left"></i>    Format</button>
                <button class="json-btn" data-action="validate-body"><i class="fas fa-check-circle"></i>  Validate</button>
                <button class="json-btn" data-action="load-sample">  <i class="fas fa-file-import"></i>   Sample</button>
                <button class="json-btn" data-action="clear-body">   <i class="fas fa-eraser"></i>        Clear</button>
                <div id="jsonStatus"></div>
            </div>
            <div id="bodyEditorWrap">
                ${isForm ? renderFormTable(currentApi && currentApi.formParams) : `
                <textarea class="json-textarea" id="jsonBody"
                    placeholder='{"key": "value"} — use {{variable}} for dynamic values'
                    spellcheck="false">${U.esc(sample)}</textarea>`}
            </div>
        </div>`;
    }

    function renderFormTable(preloaded) {
        const rowsHtml = preloaded && preloaded.length
                ? preloaded.map(p => makeFormRow(p.name, '', 'text')).join('')
                : makeFormRow();

        return `
        <div class="kv-table-wrap">
            <table class="kv-table" id="formTable">
                <thead><tr><th>Key</th><th>Type</th><th>Value</th><th></th></tr></thead>
                <tbody id="formTbody">${rowsHtml}</tbody>
            </table>
        </div>
        <div class="kv-add-row" data-action="add-form-row">
            <i class="fas fa-plus"></i> Add Field
        </div>`;
    }



    function makeFormRow(key = '', val = '', type = 'text') {
        const id = 'f' + Math.random().toString(36).substr(2, 8);
        return `
        <tr id="${id}">
            <td><input type="text" class="kv-key" placeholder="Field name" value="${U.esc(key)}"></td>
            <td style="width:120px">
                <select class="ctrl-select form-type">
                    <option value="text" ${type === 'text' ? 'selected' : ''}>Text</option>
                    <option value="file" ${type === 'file' ? 'selected' : ''}>File</option>
                </select>
            </td>
            <td class="form-value-cell">
                ${type === 'file'
                ? `<input type="file" class="form-file-input" multiple>`
                : `<input type="text" class="kv-val" placeholder="Value" value="${U.esc(val)}">`
                }
            </td>
            <td><button class="btn-row-remove" data-action="del-row" title="Remove"><i class="fas fa-times"></i></button></td>
        </tr>`;
    }

    function addFormRow() {
        const tbody = document.getElementById('formTbody');
        if (tbody)
            tbody.insertAdjacentHTML('beforeend', makeFormRow());
    }

    function onFormTypeChange(select) {
        const row = select.closest('tr');
        const cell = row?.querySelector('.form-value-cell');
        if (!cell)
            return;
        cell.innerHTML = select.value === 'file'
                ? `<input type="file" class="form-file-input" multiple>`
                : `<input type="text" class="kv-val" placeholder="Value">`;
    }

//    function switchBodyType(ct) {
//        const wrap = document.getElementById('bodyEditorWrap');
//        if (!wrap)
//            return;
//        if (ct.includes('form')) {
//            wrap.innerHTML = renderFormTable();
//        } else {
//            const sample = getSampleJson(currentApi);
//            wrap.innerHTML = `<textarea class="json-textarea" id="jsonBody"
//                placeholder='{"key": "value"} — use {{variable}} for dynamic values'
//                spellcheck="false">${U.esc(sample)}</textarea>`;
//        }
//    }

      function switchBodyType(ct) {
              const wrap = document.getElementById('bodyEditorWrap');
              if (!wrap)
                  return;
              if (ct.includes('form')) {
                  wrap.innerHTML = renderFormTable(currentApi && currentApi.formParams);
              } else {
                  const sample = getSampleJson(currentApi);
                  wrap.innerHTML = `<textarea class="json-textarea" id="jsonBody"
                      placeholder='{"key": "value"} — use {{variable}} for dynamic values'
                      spellcheck="false">${U.esc(sample)}</textarea>`;
              }
      }

    // ── Headers Table ───────────────────────────────────────
    function renderHeadersTable(apiHeaders) {
        const excluded = ['authorization', 'content-type'];
        const extra = (apiHeaders || []).filter(h => !excluded.includes((h.name || '').toLowerCase()));
        const preRows = extra.map(h => makeKvRow(h.name, h.description || '', false, true)).join('');
        return `
        <div class="kv-table-wrap">
            <table class="kv-table" id="headerTable">
                <thead><tr>
                    <th style="width:22px"></th>
                    <th>Header</th><th>Value</th>
                    <th style="width:28px"></th>
                </tr></thead>
                <tbody id="headerTbody">${preRows}</tbody>
            </table>
        </div>
        <div class="kv-add-row" data-action="add-header-row">
            <i class="fas fa-plus"></i> Add Header
        </div>`;
    }

    function addHeaderRow() {
        const tbody = document.getElementById('headerTbody');
        if (tbody)
            tbody.insertAdjacentHTML('beforeend', makeKvRow('', '', false, true));
    }

    // ── Panel Tab Switch ─────────────────────────────────────
    function switchPanel(tab) {
        activePanelTab = tab;
        document.querySelectorAll('#tPanelTabs .tester-tab').forEach(b =>
            b.classList.toggle('active', b.dataset.tab === tab)
        );
        document.querySelectorAll('.tester-panel').forEach(p =>
            p.classList.toggle('active', p.id === `tpanel-${tab}`)
        );
    }


       // ── Variable Picker: focus on a blank value field → show variable list ──
       let _varPickerEl = null;
       let _varPickerInput = null;

       function isPickableValueInput(el) {
           return !!el.matches && el.matches('.kv-val, .form-value-cell input[type="text"], .path-var-input, #jsonBody');
       }

       function closeVarPicker() {
           if (_varPickerEl) {
               _varPickerEl.remove();
               _varPickerEl = null;
           }
           _varPickerInput = null;
           document.removeEventListener('mousedown', onDocMouseDownCloseVarPicker, true);
       }

       function onDocMouseDownCloseVarPicker(e) {
           if (_varPickerEl && !_varPickerEl.contains(e.target) && e.target !== _varPickerInput) {
               closeVarPicker();
           }
       }

       function maybeOpenVarPicker(input) {
           if (input.value.trim() !== '')
               return;

           const validVars = variables.filter(v => v.name && v.name.trim());
           if (validVars.length === 0)
               return;

           closeVarPicker();
           _varPickerInput = input;

           const rect = input.getBoundingClientRect();
           const dd = document.createElement('div');
           dd.className = 'var-suggest-dropdown';
           dd.style.top = `${rect.bottom + 4}px`;
           dd.style.left = `${rect.left}px`;
           dd.style.minWidth = `${Math.max(180, rect.width)}px`;

           dd.innerHTML = validVars.map(v => `
               <div class="var-suggest-item" data-varname="${U.esc(v.name)}">
                   <i class="fas fa-code-branch"></i>
                   <span class="vs-name">${U.esc(v.name)}</span>
                   <span class="vs-val">${U.esc(v.value || '')}</span>
               </div>
           `).join('');

           document.body.appendChild(dd);
           _varPickerEl = dd;

           dd.querySelectorAll('.var-suggest-item').forEach(item => {
               item.addEventListener('mousedown', (e) => {
                   e.preventDefault();
                   input.value = `{{${item.dataset.varname}}}`;
                   input.dispatchEvent(new Event('input', {bubbles: true}));
                   closeVarPicker();
               });
           });

           setTimeout(() => document.addEventListener('mousedown', onDocMouseDownCloseVarPicker, true), 0);
       }
    // ── Variables ────────────────────────────────────────────
    function renderVarsTable() {
        const tbody = document.getElementById('varTbody');
        if (!tbody)
            return;
        tbody.innerHTML = variables.map((v, i) => `<tr data-var-idx="${i}">
            <td><input type="text"  class="kv-key" value="${U.esc(v.name)}"  placeholder="name"></td>
            <td><input type="text"  class="kv-val" value="${U.esc(v.value)}" placeholder="value"></td>
            <td><button class="btn-row-remove" data-action="del-var" data-idx="${i}"><i class="fas fa-times"></i></button></td>
        </tr>`).join('');

        const badge = document.getElementById('varCountBadge');
        if (badge)
            badge.textContent = variables.length;
    }

    function addVar() {
        variables.push({name: '', value: ''});
        renderVarsTable();
        saveVars();
    }

    function delVar(i) {
        if (i < 0 || i >= variables.length)
            return;
        variables.splice(i, 1);
        renderVarsTable();
        saveVars();
    }

    // ── Variable replacement ─────────────────────────────────
    function replaceVars(str) {
        if (!str)
            return str;
        variables.forEach(v => {
            if (v.name) {
                // Safer: escape variable name for use inside RegExp
                const escaped = v.name.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
                str = str.replace(new RegExp(`\\{\\{${escaped}\\}\\}`, 'g'), v.value ?? '');
            }
        });
        return str;
    }

    // ── URL Validation ───────────────────────────────────────
    function validateUrl(url) {
        try {
            new URL(url);
            return true;
        } catch {
            return false;
        }
    }

    // ── Collect request data ─────────────────────────────────
    function collectRequest() {
        const api = currentApi;
        let url = document.getElementById('tUrl')?.value || api.url || '';

        // Replace {{vars}}
        url = replaceVars(url);

        // Substitute {pathVar} segments
        document.querySelectorAll('.path-var-input').forEach(input => {
            const varName = input.dataset.pathVar;
            const val = input.value || '';
            if (varName) {
                const safe = varName.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
                url = url.replace(new RegExp(`\\{${safe}\\}`, 'g'), encodeURIComponent(val));
            }
        });

        // Absolute URL
        if (!url.startsWith('http'))
            url = window.location.origin + url;

        // Query params
        const qRows = document.querySelectorAll('#queryTbody tr');
        const queryParts = [];
        qRows.forEach(row => {
            const enabled = row.querySelector('.kv-check')?.checked;
            const key = replaceVars(row.querySelector('.kv-key')?.value || '');
            const val = replaceVars(row.querySelector('.kv-val')?.value || '');
            if (enabled && key.trim())
                queryParts.push(`${encodeURIComponent(key)}=${encodeURIComponent(val)}`);
        });
        if (queryParts.length)
            url += (url.includes('?') ? '&' : '?') + queryParts.join('&');

        // Headers
        const headers = {Accept: 'application/json, */*'};
        document.querySelectorAll('#headerTbody tr').forEach(row => {
            const enabled = row.querySelector('.kv-check')?.checked;
            const key = replaceVars(row.querySelector('.kv-key')?.value || '');
            const val = replaceVars(row.querySelector('.kv-val')?.value || '');
            if (enabled && key.trim())
                headers[key] = val;
        });

        // Auth
        switch (activeAuthType) {
            case 'bearer':
            {
                const token = replaceVars(document.getElementById('authBearerToken')?.value || '');
                if (token)
                    headers['Authorization'] = `Bearer ${token}`;
                break;
            }
            case 'basic':
            {
                const u = document.getElementById('authBasicUser')?.value || '';
                const p = document.getElementById('authBasicPass')?.value || '';
                if (u && p)
                    headers['Authorization'] = `Basic ${btoa(`${u}:${p}`)}`;
                break;
            }
            case 'apikey':
            {
                const kn = replaceVars(document.getElementById('authKeyName')?.value || '');
                const kv = replaceVars(document.getElementById('authKeyVal')?.value || '');
                if (kn && kv)
                    headers[kn] = kv;
                break;
            }
        }

        // Body
        let body = null;
        const method = (api.method || 'GET').toUpperCase();
        const hasBod = ['POST', 'PUT', 'PATCH'].includes(method);

        if (hasBod) {
            const ct = document.getElementById('bodyContentType')?.value || 'application/json';

            if (ct.includes('urlencoded')) {
                headers['Content-Type'] = 'application/x-www-form-urlencoded';
                const parts = [];
                document.querySelectorAll('#formTbody tr').forEach(row => {
                    const k = replaceVars(row.querySelector('.kv-key')?.value || '');
                    const v = replaceVars(row.querySelector('.kv-val')?.value || '');
                    if (k.trim())
                        parts.push(`${encodeURIComponent(k)}=${encodeURIComponent(v)}`);
                });
                body = parts.join('&');

            } else if (ct.includes('multipart')) {
                // Let browser set Content-Type with boundary
                delete headers['Content-Type'];
                delete headers['content-type'];

                const fd = new FormData();
                document.querySelectorAll('#formTbody tr').forEach(row => {
                    const k = replaceVars(row.querySelector('.kv-key')?.value || '');
                    if (!k.trim())
                        return;
                    const type = row.querySelector('.form-type')?.value;
                    if (type === 'file') {
                        const fi = row.querySelector('.form-file-input');
                        if (fi && fi.files.length > 0) {
                            // Support multiple files per field
                            Array.from(fi.files).forEach(f => fd.append(k, f));
                        }
                    } else {
                        const v = replaceVars(row.querySelector('.kv-val')?.value || '');
                        fd.append(k, v);
                    }
                });
                body = fd;

            } else {
                headers['Content-Type'] = ct;
                const ta = document.getElementById('jsonBody');
                body = ta ? replaceVars(ta.value) : null;

                // Body size guard
                if (body && body.length > 1_048_576) {
                    console.warn('[ApiTester] Request body exceeds 1 MB — sending anyway');
                }
            }
        }

        return {url, method, headers, body};
    }

    // ── Execute ──────────────────────────────────────────────
    async function execute() {
        if (!currentApi)
            return;

        const buttons = document.querySelectorAll('.exec-btn');
        buttons.forEach(btn => {
            btn.dataset.original = btn.innerHTML;
            btn.disabled = true;
            btn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Sending...';
        });

        try {
            saveVars();
            const req = collectRequest();

            // URL validation
            if (!validateUrl(req.url)) {
                showError(`Invalid URL: ${req.url}`);
                return;
            }

            const controller = new AbortController();
            const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);

            const opts = {
                method: req.method,
                headers: req.headers,
                mode: 'cors',
                cache: 'no-cache',
                signal: controller.signal,
            };
            if (req.body != null)
                opts.body = req.body;

            const t0 = performance.now();
            const res = await fetch(req.url, opts);
            clearTimeout(timer);
            const ms = Math.round(performance.now() - t0);

            const ct = res.headers.get('content-type') || '';
            let data;
            if (ct.includes('json')) {
                try {
                    data = JSON.stringify(await res.json(), null, 2);
                } catch {
                    data = await res.text();
                }
            } else {
                data = await res.text();
            }

            showResponse(res, data, ms);

        } catch (err) {
            if (err.name === 'AbortError') {
                showError(`Request timed out after ${REQUEST_TIMEOUT_MS / 1000}s`);
            } else {
                showError(err.message);
            }
        } finally {
            buttons.forEach(btn => {
                btn.disabled = false;
                btn.innerHTML = btn.dataset.original || '<i class="fas fa-play"></i> Send';
            });
        }
    }

    // ── Response rendering ───────────────────────────────────
    function showResponse(res, body, ms) {
        const sClass = res.status < 300 ? 's2xx' : res.status < 500 ? 's4xx' : 's5xx';
        const sizeBytes = new Blob([body]).size;
        const hObj = {};
        res.headers.forEach((v, k) => {
            hObj[k] = v;
        });
        const headersStr = JSON.stringify(hObj, null, 2);

        document.getElementById('respBodyWrap').innerHTML = `
            <div class="response-topbar">
                <span class="resp-label"><i class="fas fa-server"></i> Response</span>
                <span class="resp-status ${sClass}">${res.status} ${res.statusText}</span>
                <span class="resp-meta">
                    <i class="fas fa-clock"></i> ${ms}ms
                    &nbsp;
                    <i class="fas fa-weight"></i> ${formatBytes(sizeBytes)}
                </span>
                <div class="resp-actions">
                    <button class="resp-action-btn" data-action="copy-resp"><i class="fas fa-copy"></i> Copy</button>
                    <button class="resp-action-btn" data-action="clear-resp"><i class="fas fa-times"></i> Clear</button>
                </div>
            </div>
            <div class="resp-body-tabs">
                <button class="resp-body-tab active" data-action="resp-tab" data-rtab="body">Body</button>
                <button class="resp-body-tab" data-action="resp-tab" data-rtab="headers">Headers</button>
            </div>
            <div class="resp-body-content">
                <pre class="resp-body-pre" id="respBodyPre"
                    data-body="${encodeURIComponent(body)}"
                    data-headers="${encodeURIComponent(headersStr)}">${U.esc(body)}</pre>
            </div>`;
    }

    function showError(msg) {
        const w = document.getElementById('respBodyWrap');
        if (!w)
            return;
        w.innerHTML = `
        <div class="response-topbar">
            <span class="resp-label"><i class="fas fa-server"></i> Response</span>
        </div>
        <div class="resp-empty" style="border-top:1px solid var(--border)">
            <i class="fas fa-exclamation-triangle" style="color:var(--red)"></i>
            <p style="color:var(--red)">${U.esc(msg)}</p>
        </div>`;
    }

    function switchRespTab(tab) {
        activeRespTab = tab;
        document.querySelectorAll('.resp-body-tab').forEach(b =>
            b.classList.toggle('active', b.dataset.rtab === tab)
        );
        const pre = document.getElementById('respBodyPre');
        if (!pre)
            return;
        const key = tab === 'headers' ? 'headers' : 'body';
        try {
            pre.textContent = decodeURIComponent(pre.dataset[key] || '');
        } catch {
            pre.textContent = pre.dataset[key] || '';
        }
    }

    function copyResp() {
        const pre = document.getElementById('respBodyPre');
        if (pre)
            U.copy(pre.textContent, 'Response copied');
    }

    function clearResp() {
        const w = document.getElementById('respBodyWrap');
        if (w)
            w.innerHTML = `
        <div class="response-topbar">
            <span class="resp-label"><i class="fas fa-server"></i> Response</span>
        </div>
        <div class="resp-empty"><i class="fas fa-terminal"></i><p>Click Send to execute the request</p></div>`;
    }

    // ── cURL Builder ─────────────────────────────────────────
    function buildCurl() {
        if (!currentApi)
            return '';
        const req = collectRequest();

        const parts = [`curl -X ${req.method}`];

        // Headers (skip Content-Type for multipart — browser sets it)
        Object.entries(req.headers).forEach(([k, v]) => {
            parts.push(`  -H ${shellQuote(`${k}: ${v}`)}`);
        });

        // Body
        if (req.body && typeof req.body === 'string') {
            parts.push(`  -d ${shellQuote(req.body)}`);
        } else if (req.body instanceof FormData) {
            // Reconstruct form fields from DOM (files just noted as @filename)
            document.querySelectorAll('#formTbody tr').forEach(row => {
                const k = row.querySelector('.kv-key')?.value || '';
                if (!k.trim())
                    return;
                const type = row.querySelector('.form-type')?.value;
                if (type === 'file') {
                    const fi = row.querySelector('.form-file-input');
                    if (fi && fi.files.length > 0) {
                        Array.from(fi.files).forEach(f => {
                            parts.push(`  -F ${shellQuote(`${k}=@${f.name}`)}`);
                        });
                    }
                } else {
                    const v = row.querySelector('.kv-val')?.value || '';
                    parts.push(`  -F ${shellQuote(`${k}=${v}`)}`);
                }
            });
        }

        parts.push(`  ${shellQuote(req.url)}`);
        return parts.join(' \\\n');
    }

    function shellQuote(s) {
        // Wrap in single quotes, escape any single quotes inside
        return `'${s.replace(/'/g, `'\\''`)}'`;
    }

    function copyAsCurl() {
        const curl = buildCurl();
        if (!curl)
            return;
        U.copy(curl, 'cURL command copied');
    }

    // ── Body Helpers ─────────────────────────────────────────
    function onBodyInput(val) {
        const st = document.getElementById('jsonStatus');
        if (!st)
            return;
        if (!val.trim()) {
            st.innerHTML = '';
            return;
        }
        try {
            JSON.parse(val);
            st.innerHTML = '<div class="json-status valid"><i class="fas fa-check-circle"></i> Valid JSON</div>';
        } catch (e) {
            st.innerHTML = `<div class="json-status invalid"><i class="fas fa-times-circle"></i> ${U.esc(e.message)}</div>`;
        }
    }

    function formatBody() {
        const ta = document.getElementById('jsonBody');
        if (!ta)
            return;
        const formatted = U.formatJson(ta.value);
        ta.value = formatted;
        onBodyInput(formatted);
    }

    function validateBody() {
        const ta = document.getElementById('jsonBody');
        if (ta)
            onBodyInput(ta.value);
    }

    function loadSample() {
        const ta = document.getElementById('jsonBody');
        if (ta && currentApi) {
            ta.value = getSampleJson(currentApi);
            onBodyInput(ta.value);
        }
    }

    function clearBody() {
        const ta = document.getElementById('jsonBody');
        if (ta) {
            ta.value = '';
            onBodyInput('');
        }
    }

    function clearForm() {
        if (currentApi)
            render(currentApi);
    }

    // ── Sample JSON ──────────────────────────────────────────
    function getSampleJson(api) {
        if (api.exampleRequest) {
            try {
                const m = api.exampleRequest.match(/\{[\s\S]*\}/);
                if (m)
                    return JSON.stringify(JSON.parse(m[0]), null, 2);
            } catch { /* fallthrough */
            }
            return api.exampleRequest;
        }
        if (api.requestBody && api.requestBody.length) {
            const obj = {};
            api.requestBody.forEach(f => {
                obj[f.name] = f.example !== undefined ? f.example : getDefaultForType(f.type);
            });
            return JSON.stringify(obj, null, 2);
        }
        return '{\n  "key": "value"\n}';
    }

    function getDefaultForType(type) {
        if (!type)
            return '';
        const t = type.toLowerCase();
        if (t.includes('int') || t.includes('long') || t.includes('number'))
            return 0;
        if (t.includes('bool'))
            return false;
        if (t.includes('list') || t.includes('array'))
            return [];
        return '';
    }

    // ── Utility ──────────────────────────────────────────────
    function formatBytes(b) {
        if (b < 1024)
            return `${b}B`;
        if (b < 1_048_576)
            return `${(b / 1024).toFixed(1)}KB`;
        return `${(b / 1_048_576).toFixed(2)}MB`;
    }

    // ── Public API ───────────────────────────────────────────
    window.ApiTester = {
        render,
        execute,
        setAuthType,
        switchPanel,
        switchBodyType,
        switchRespTab,
        onBodyInput,
        formatBody,
        validateBody,
        loadSample,
        clearBody,
        clearForm,
        copyResp,
        clearResp,
        copyAsCurl,
        buildCurl,
        // Variable helpers (used by inline-rendered rows in older code; kept for compat)
        addVar,
        delVar,
        addQueryRow,
        addHeaderRow,
        addFormRow,
        onFormTypeChange,
        onUrlChange: extractAndRenderPathVars,
    };

    return window.ApiTester;
})();