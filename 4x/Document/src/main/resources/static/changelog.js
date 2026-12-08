/* ============================================================
   changelog.js — Changelog Page Logic (multi-file)
   ============================================================ */

(function() {
    'use strict';

    const changelogBody = document.getElementById('changelogBody');
    const changelogList = document.getElementById('changelogList');

    let allNotes = {};       // { name: content }
    let currentName = null;

    document.addEventListener('DOMContentLoaded', () => {
        loadChangelog();
    });

    async function loadChangelog() {
        try {
            const response = await fetch('./release-notes');

            if (!response.ok) {
                throw new Error(`HTTP error! status: ${response.status}`);
            }

            allNotes = await response.json();
            renderSidebar();

            const names = Object.keys(allNotes);
            if (names.length > 0) {
                selectNote(names[0]);
            } else {
                renderEmpty();
            }

        } catch (error) {
            console.error('Error loading changelog:', error);
            renderSidebarError();
            renderError();
        }
    }

    function renderSidebar() {
        const names = Object.keys(allNotes);

        if (names.length === 0) {
            changelogList.innerHTML = `
                <div class="sidebar-loading" style="color:var(--text-3)">
                    <i class="fas fa-file-alt"></i>
                    <span>No changelog files</span>
                </div>
            `;
            return;
        }

        changelogList.innerHTML = names.map(name => `
            <div class="changelog-item" data-name="${escapeHtml(name)}" onclick="ChangelogPage.select('${escapeHtml(name)}')">
                <span class="changelog-item-name">${escapeHtml(name)}</span>
            </div>
        `).join('');
    }

    function selectNote(name) {
        if (!(name in allNotes)) return;
        currentName = name;

        // active state in sidebar
        document.querySelectorAll('.changelog-item').forEach(el => {
            el.classList.toggle('active', el.dataset.name === name);
        });

        renderChangelog(allNotes[name]);
    }

    function renderChangelog(text) {
        if (!text || text.trim() === '') {
            renderEmpty();
            return;
        }

        const parsed = parseChangelog(text);

        if (parsed && parsed.length > 0) {
            renderStructured(parsed);
        } else {
            renderPlainText(text);
        }
    }

    function parseChangelog(text) {
        const lines = text.split('\n');
        const versions = [];
        let currentVersion = null;
        let currentType = null;
        let currentChanges = [];

        for (let line of lines) {
            line = line.trim();
            if (!line) continue;

            const versionMatch = line.match(/^##\s*\[?v?(\d+\.\d+\.?\d*)\]?\s*-?\s*(\d{4}-\d{2}-\d{2})?/i);
            if (versionMatch) {
                if (currentVersion) {
                    if (currentType && currentChanges.length > 0) {
                        if (!currentVersion.groups[currentType]) {
                            currentVersion.groups[currentType] = [];
                        }
                        currentVersion.groups[currentType].push(...currentChanges);
                        currentChanges = [];
                    }
                    versions.push(currentVersion);
                }
                currentVersion = {
                    version: versionMatch[1],
                    date: versionMatch[2] || '',
                    groups: {}
                };
                currentType = null;
                continue;
            }

            const typeMatch = line.match(/^###\s*(Added|Fixed|Changed|Deprecated|Removed|Security)/i);
            if (typeMatch && currentVersion) {
                if (currentType && currentChanges.length > 0) {
                    if (!currentVersion.groups[currentType]) {
                        currentVersion.groups[currentType] = [];
                    }
                    currentVersion.groups[currentType].push(...currentChanges);
                    currentChanges = [];
                }
                currentType = typeMatch[1].toLowerCase();
                continue;
            }

            const itemMatch = line.match(/^[-*]\s+(.+)$/);
            if (itemMatch && currentVersion) {
                currentChanges.push(itemMatch[1]);
            }
        }

        if (currentVersion) {
            if (currentType && currentChanges.length > 0) {
                if (!currentVersion.groups[currentType]) {
                    currentVersion.groups[currentType] = [];
                }
                currentVersion.groups[currentType].push(...currentChanges);
            }
            versions.push(currentVersion);
        }

        return versions.length > 0 ? versions : null;
    }

    function renderStructured(versions) {
        const html = versions.map((v, index) => `
            <div class="version-section">
                <div class="version-header">
                    <span class="version-number">v${escapeHtml(v.version)}</span>
                    ${v.date ? `<span class="version-date">${escapeHtml(v.date)}</span>` : ''}
                    ${index === 0 ? '<span class="version-badge latest">Latest</span>' : ''}
                </div>
                ${Object.entries(v.groups).map(([type, changes]) => `
                    <div class="change-group">
                        <div class="change-type ${type}">
                            <i class="fas ${getTypeIcon(type)}"></i>
                            ${escapeHtml(type.charAt(0).toUpperCase() + type.slice(1))}
                        </div>
                        <ul class="change-list">
                            ${changes.map(c => `<li class="change-item">${escapeHtml(c)}</li>`).join('')}
                        </ul>
                    </div>
                `).join('')}
            </div>
        `).join('');

        changelogBody.innerHTML = html;
    }

    function renderPlainText(text) {
        changelogBody.innerHTML = `<pre class="changelog-pre">${escapeHtml(text)}</pre>`;
    }

    function renderEmpty() {
        changelogBody.innerHTML = `
            <div class="empty-state">
                <i class="fas fa-file-alt"></i>
                <p>No changelog available</p>
            </div>
        `;
    }

    function renderError() {
        changelogBody.innerHTML = `
            <div class="empty-state">
                <i class="fas fa-exclamation-triangle" style="color:var(--red)"></i>
                <p style="color:var(--red)">Failed to load changelog</p>
            </div>
        `;
    }

    function renderSidebarError() {
        changelogList.innerHTML = `
            <div class="sidebar-loading" style="color:var(--red)">
                <i class="fas fa-exclamation-circle"></i>
                <span>Failed to load files</span>
            </div>
        `;
    }

    function getTypeIcon(type) {
        const icons = {
            added: 'fa-plus',
            fixed: 'fa-wrench',
            changed: 'fa-edit',
            deprecated: 'fa-exclamation-triangle',
            removed: 'fa-trash',
            security: 'fa-shield-alt'
        };
        return icons[type] || 'fa-circle';
    }

    function escapeHtml(unsafe) {
        if (!unsafe) return '';
        return String(unsafe)
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#039;");
    }

    // Expose for sidebar onclick
    window.ChangelogPage = {
        select: selectNote
    };

})();