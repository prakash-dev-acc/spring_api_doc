/* ============================================================
 logs.js — Log Viewer
 /**
  * @author Prakasha.prusty/prakash.dev.acc@gmail.com
  * 02-Mar-2026
  */
 ============================================================ */

const LogPage = (function () {
    const U = window.RealmUtils;

    let currentFile = null;
    let autoReloadInterval = null;
    let logLevelFilter = 'ALL';

    // ---- Init ----
    document.addEventListener('DOMContentLoaded', () => {
        loadLogFilesList();
        setupEventListeners();
    });

    // ---- Setup Event Listeners ----
    function setupEventListeners() {
        // Log file select
        const fileSelect = document.getElementById('logFileSelect');
        if (fileSelect) {
            fileSelect.addEventListener('change', () => {
                currentFile = fileSelect.value;
                LogPage.fetch();
            });
        }

        // Level filters
        document.querySelectorAll('.level-badge').forEach(badge => {
            badge.addEventListener('click', () => {
                document.querySelectorAll('.level-badge').forEach(b => b.classList.remove('active'));
                badge.classList.add('active');
                logLevelFilter = badge.dataset.level;
                filterAndRenderLogs();
            });
        });

        // Search
        const logSearch = document.getElementById('logSearch');
        if (logSearch) {
            logSearch.addEventListener('input', () => {
                filterAndRenderLogs();
            });
        }
    }

    // ---- Load Log Files List ----
    async function loadLogFilesList() {
        try {
            const res = await fetch('./logs/list');
            if (!res.ok)
                throw new Error('Failed to load log files');

            const files = await res.json();
            const select = document.getElementById('logFileSelect');

            if (!select)
                return;

            // Clear existing options
            select.innerHTML = '';

            if (files.length === 0) {
                select.innerHTML = '<option value="">No log files found</option>';
                return;
            }

            // Add log files as options
            files.forEach(file => {
                const opt = document.createElement('option');
                opt.value = file;
                opt.textContent = file;
                select.appendChild(opt);
            });

            // Set first file as selected
            if (files.length > 0) {
                select.value = files[0];
                currentFile = files[0];
            }
        } catch (e) {
            console.error('Error loading log files:', e);
        }
    }

    // ---- Fetch Logs ----
    window.LogPage = window.LogPage || {};
    window.LogPage.fetch = async function() {
        if (!currentFile)
            return;

        const lines = document.getElementById('logLines')?.value || 500;
        const btn = document.getElementById('fetchBtn');

        if (btn) {
            btn.disabled = true;
            btn.innerHTML = '<i class="fas fa-spinner fa-spin"></i>';
        }

        try {
            const res = await fetch(`./logs/file?fileName=${encodeURIComponent(currentFile)}&lines=${lines}`);

            if (!res.ok) {
                U.toast('Failed to load log file', 'error');
                return;
            }

            const content = await res.text();
            displayLogs(content);

            // Update timestamp
            const now = new Date().toLocaleTimeString();
            const lastFetched = document.getElementById('lastFetched');
            if (lastFetched)
                lastFetched.textContent = now;

            // Show stats bar
            document.getElementById('logStatsBar').style.display = 'flex';

        } catch (e) {
            U.toast('Error: ' + e.message, 'error');
        } finally {
            if (btn) {
                btn.disabled = false;
                btn.innerHTML = '<i class="fas fa-download"></i>';
            }
        }
    };

    // ---- Display Logs ----
    let allLogs = [];

    function displayLogs(content) {
        allLogs = content.split('\n'); // .filter(line => line.trim())
        filterAndRenderLogs();
    }

    // ---- Filter and Render ----
    function filterAndRenderLogs() {
        const searchTerm = document.getElementById('logSearch')?.value || '';
        const output = document.getElementById('logOutput');

        if (!output)
            return;

        let logs = allLogs;

        // Filter by level
        if (logLevelFilter !== 'ALL') {
            logs = logs.filter(line => line.includes(logLevelFilter));
        }

        // Filter by search term
        if (searchTerm.trim()) {
            logs = logs.filter(line => line.toLowerCase().includes(searchTerm.toLowerCase()));
        }

        // Update stats
        updateLogStats();

        // Render
        if (logs.length === 0) {
            output.innerHTML = '<div class="log-entry log-empty"><p>No matching logs</p></div>';
            return;
        }

        output.innerHTML = logs.map(line => {
                if (!line.trim()) {
                    return `<div class="log-entry log-spacer">&nbsp;</div>`;
                }
                const level = getLogLevel(line);
                const levelClass = `log-level-${level.toLowerCase()}`;
                return `<div class="log-entry ${levelClass}">${U.esc(line)}</div>`;
            }).join('');
    }

    // ---- Get Log Level ----
    function getLogLevel(line) {
        if (line.includes('ERROR'))
            return 'ERROR';
        if (line.includes('WARN'))
            return 'WARN';
        if (line.includes('INFO'))
            return 'INFO';
        if (line.includes('DEBUG'))
            return 'DEBUG';
        return 'LOG';
    }

    // ---- Update Stats ----
    function updateLogStats() {
        const counts = {total: 0, info: 0, warn: 0, error: 0, debug: 0};

        allLogs.forEach(line => {
            counts.total++;
            if (line.includes('ERROR'))
                counts.error++;
            else if (line.includes('WARN'))
                counts.warn++;
            else if (line.includes('DEBUG'))
                counts.debug++;
            else if (line.includes('INFO'))
                counts.info++;
        });

        document.getElementById('statTotal').textContent = counts.total;
        document.getElementById('statInfo').textContent = counts.info;
        document.getElementById('statWarn').textContent = counts.warn;
        document.getElementById('statError').textContent = counts.error;
        document.getElementById('statDebug').textContent = counts.debug;
    }

    // ---- Reload ----
    window.LogPage.reload = function() {
        LogPage.fetch();
    };

    // ---- Clear Display ----
    window.LogPage.clearDisplay = function() {
        const output = document.getElementById('logOutput');
        if (output)
            output.innerHTML = '<div class="log-empty"><i class="fas fa-terminal"></i><p>Logs cleared</p></div>';
        allLogs = [];
    };

    // ---- Copy All ----
    window.LogPage.copyAll = function() {
        const text = allLogs.join('\n');
        U.copy(text, 'All logs copied');
    };

    // ---- Toggle Auto Reload ----
    window.LogPage.toggleAutoReload = function(enabled) {
        if (autoReloadInterval) {
            clearInterval(autoReloadInterval);
            autoReloadInterval = null;
        }

        if (enabled) {
            const interval = parseInt(document.getElementById('reloadInterval')?.value || 10000);
            autoReloadInterval = setInterval(() => LogPage.fetch(), interval);
        }
    };

    // ---- Download current file ----
    window.LogPage.download = function() {
        if (!currentFile) {
            U.toast('No log file selected', 'error');
            return;
        }
        const url = `./logs/download?fileName=${encodeURIComponent(currentFile)}`;
        const a = document.createElement('a');
        a.href = url;
        a.download = currentFile;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
    };

    return window.LogPage;
})();

