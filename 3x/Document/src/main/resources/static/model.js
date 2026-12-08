/*
 * model.js - Data Model Designer for Entities, DTOs and Enums
 */
 /**
  * @author Prakasha.prusty/prakash.dev.acc@gmail.com
  * 02-Mar-2026
  */

// ==================== MODEL MODULE ====================
const ModelModule = (function () {
    // Private variables
    let allEntities = [];
    let allDtos = [];
    let allEnums = [];  // New array for enums
    let releaseNotes = null;
    let currentFilter = 'entities';  // Default to entities
    let currentSearchTerm = '';

    // DOM Elements will be queried when needed

    // ==================== INITIALIZATION ====================
    function init() {
        loadEntities();
        loadDtos();
        loadEnums();  // Load enums
        loadReleaseNotes();
        setupEventListeners();
    }

    // ==================== EVENT LISTENERS ====================
    function setupEventListeners() {
        // Search input
        const modelSearch = document.getElementById('modelSearch');
        if (modelSearch) {
            modelSearch.addEventListener('input', function () {
                currentSearchTerm = this.value.toLowerCase().trim();
                filterAndRender();
            });
        }

        // Type tabs - Updated for enums
        const typeTabs = document.querySelectorAll('.mtype-tab');
        typeTabs.forEach(tab => {
            tab.addEventListener('click', function () {
                typeTabs.forEach(t => t.classList.remove('active'));
                this.classList.add('active');
                currentFilter = this.dataset.type;
                filterAndRender();
            });
        });
    }

    // ==================== DATA LOADING ====================
    async function loadEntities() {
        try {
            const response = await fetch('./entities');
            if (!response.ok)
                throw new Error(`HTTP error! status: ${response.status}`);
            allEntities = await response.json();
            updateStats();
            if (currentFilter === 'entities')
                filterAndRender();
        } catch (error) {
            console.error('Error loading entities:', error);
        }
    }

    async function loadDtos() {
        try {
            const response = await fetch('./dtos');
            if (!response.ok)
                throw new Error(`HTTP error! status: ${response.status}`);
            allDtos = await response.json();
            updateStats();
            if (currentFilter === 'dtos')
                filterAndRender();
        } catch (error) {
            console.error('Error loading DTOs:', error);
        }
    }

    // New function to load enums
    async function loadEnums() {
        try {
            // You'll need to create this endpoint
            const response = await fetch('./enums');
            if (!response.ok)
                throw new Error(`HTTP error! status: ${response.status}`);
            allEnums = await response.json();
            updateStats();
            if (currentFilter === 'enums')
                filterAndRender();
        } catch (error) {
            console.error('Error loading enums:', error);
        }
    }

    async function loadReleaseNotes() {
        try {
            const releaseBody = document.getElementById('releaseBody');
            if (!releaseBody) return;

            releaseBody.innerHTML = `
                <div class="sidebar-loading">
                    <i class="fas fa-spinner fa-spin"></i>
                    <span>Loading release notes...</span>
                </div>
            `;

            const response = await fetch('./release-notes');
            if (!response.ok)
                throw new Error(`HTTP error! status: ${response.status}`);

            const text = await response.text();
            renderPlainTextReleaseNotes(text);

        } catch (error) {
            console.error('Error loading release notes:', error);
            // Use mock data if endpoint doesn't exist
            renderPlainTextReleaseNotes(getMockReleaseNotes());
        }
    }

    function getMockReleaseNotes() {
        return `
              FEATURE COMMING SOON.....
        `;
    }
    // ==================== ENTITY GROUPING ====================
    function getEntityGroupName(entity) {
        const name = (entity.groupName || '').trim();
        return (name || 'GENERAL').toUpperCase();
    }

    function groupEntities(items) {
        const groups = {};
        items.forEach(item => {
            const g = getEntityGroupName(item);
            (groups[g] = groups[g] || []).push(item);
        });

        const sortedKeys = Object.keys(groups).sort((a, b) => {
            if (a === 'GENERAL') return 1;
            if (b === 'GENERAL') return -1;
            return a.localeCompare(b);
        });

        const sorted = {};
        sortedKeys.forEach(k => sorted[k] = groups[k]);
        return sorted;
    }

    window.toggleModelGroup = function (name) {
        const el = document.querySelector(`.model-group[data-group="${CSS.escape(name)}"]`);
        if (el) el.classList.toggle('collapsed');
    };
    // ==================== RENDER FUNCTIONS ====================
    function filterAndRender() {
        let items = [];

        switch (currentFilter) {
            case 'entities':
                items = allEntities.map(item => ({
                        ...item,
                        type: 'entity',
                        icon: 'fa-database',
                        color: '#4361ee'
                    }));
                break;
            case 'dtos':
                items = allDtos.map(item => ({
                        ...item,
                        type: 'dto',
                        icon: 'fa-file-code',
                        color: '#f093fb'
                    }));
                break;
            case 'enums':
                items = allEnums.map(item => ({
                        ...item,
                        type: 'enum',
                        icon: 'fa-list-ul',
                        color: '#10b981'
                    }));
                break;
        }

        // Apply search filter
        if (currentSearchTerm) {
            items = items.filter(item =>
                item.name && item.name.toLowerCase().includes(currentSearchTerm)
            );
        }

        // Sort alphabetically
        items = items.sort((a, b) => (a.name || '').localeCompare(b.name || ''));

        renderModelList(items);
    }

    function renderModelList(items) {
        const modelList = document.getElementById('modelList');
        if (!modelList) return;

        if (!items || items.length === 0) {
            modelList.innerHTML = `
                <div class="sidebar-loading" style="color:var(--text-3)">
                    <i class="fas fa-search"></i>
                    <span>No matching ${currentFilter} found</span>
                </div>
            `;
            return;
        }

        if (currentFilter === 'entities') {
            renderEntityGroups(items);
            return;
        }

        modelList.innerHTML = items.map(item => renderModelItem(item)).join('');
    }

    function renderModelItem(item) {
        return `
            <div class="model-item" data-name="${escapeHtml(item.name)}" data-type="${item.type}" onclick="ModelModule.showModelDetails('${escapeHtml(item.name)}', '${item.type}')">
                <div class="model-item-icon" style="background: ${item.color}20; color: ${item.color}">
                    <i class="fas ${item.icon}"></i>
                </div>
                <div class="model-item-info">
                    <div class="model-item-name">${escapeHtml(item.name || 'Unnamed')}</div>
                    <div class="model-item-meta">
                        <span class="model-type">${item.type}</span>
                        <span class="model-fields">
                            ${item.type === 'enum' ?
                    `${item.values?.length || 0} values` :
                    `${item.fields?.length || 0} fields`}
                        </span>
                    </div>
                </div>
                <i class="fas fa-chevron-right model-item-arrow"></i>
            </div>`;
    }

    function renderEntityGroups(items) {
        const modelList = document.getElementById('modelList');
        const groups = groupEntities(items);

        modelList.innerHTML = Object.entries(groups).map(([groupName, groupItems]) => `
            <div class="model-group" data-group="${escapeHtml(groupName)}">
                <div class="model-group-header" onclick="toggleModelGroup('${escapeHtml(groupName)}')">
                    <div class="model-group-icon"><i class="fas fa-layer-group"></i></div>
                    <span class="model-group-name">${escapeHtml(groupName)}</span>
                    <span class="model-group-count">${groupItems.length}</span>
                    <i class="fas fa-chevron-down model-group-chevron"></i>
                </div>
                <div class="model-group-items">
                    ${groupItems.map(item => renderModelItem(item)).join('')}
                </div>
            </div>
        `).join('');
    }

    function showModelDetails(name, type) {
        let item;
        switch (type) {
            case 'entity':
                item = allEntities.find(e => e.name === name);
                break;
            case 'dto':
                item = allDtos.find(d => d.name === name);
                break;
            case 'enum':
                item = allEnums.find(e => e.name === name);
                break;
        }

        if (!item)
            return;

        // Show workspace
        document.getElementById('contentEmpty').style.display = 'none';
        document.getElementById('modelWorkspace').style.display = 'block';

        switch (type) {
            case 'entity':
                renderEntityDetails(item);
                break;
            case 'dto':
                renderDtoDetails(item);
                break;
            case 'enum':
                renderEnumDetails(item);
                break;
        }
    }

    function renderEntityDetails(entity) {
        let fieldsHtml = '';
        if (entity.fields && entity.fields.length > 0) {
            fieldsHtml = entity.fields.map(field => `
            <tr>
                <td class="field-name-cell"><code>${escapeHtml(field.name || '')}</code></td>
                <td class="field-type-cell"><span class="field-type-badge">${escapeHtml(field.type || '')}</span></td>
                <td class="field-req-cell">${field.required ?
                        '<span class="required-badge">Req</span>' :
                        '<span class="optional-badge">Opt</span>'}</td>
                <td class="field-size-cell">${field.size ?
                        `<span class="size-badge">${escapeHtml(field.size)}</span>` : '-'}</td>
                <td class="field-desc-cell">${field.description ?
                        escapeHtml(field.description) : '-'}</td>
            </tr>
        `).join('');
        } else {
            fieldsHtml = '<tr><td colspan="5" class="text-center">No fields defined</td></tr>';
        }

        document.getElementById('modelWsHeader').innerHTML = `
            <div class="detail-header entity-header">
                <div class="detail-title">
                    <h2><i class="fas fa-cube"></i> ${escapeHtml(entity.name)}</h2>
                    ${entity.description ? `<p>${escapeHtml(entity.description)}</p>` : ''}
                </div>
                <div class="detail-stats">
                    <span class="stat-badge">${entity.fields?.length || 0} fields</span>
                </div>
            </div>
        `;

        document.getElementById('modelWsBody').innerHTML = `
            <div class="detail-content">
                <table class="compact-table">
                    <thead>
                        <tr>
                            <th>Field</th>
                            <th>Type</th>
                            <th>Req</th>
                            <th>Size</th>
                            <th>Description</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${fieldsHtml}
                    </tbody>
                </table>
            </div>
        `;
    }


    function renderDtoDetails(dto) {
        let fieldsHtml = '';
        if (dto.fields && dto.fields.length > 0) {
            fieldsHtml = dto.fields.map(field => `
            <tr>
                <td class="field-name-cell"><code>${escapeHtml(field.name || '')}</code></td>
                <td class="field-type-cell"><span class="field-type-badge">${escapeHtml(field.type || '')}</span></td>
                <td class="field-desc-cell">${field.description ?
                        escapeHtml(field.description).replace(/\n/g, '<br>') : '-'}</td>
            </tr>
        `).join('');
        } else {
            fieldsHtml = '<tr><td colspan="3" class="text-center">No fields defined</td></tr>';
        }

        document.getElementById('modelWsHeader').innerHTML = `
            <div class="detail-header dto-header">
                <div class="detail-title">
                    <h2><i class="fas fa-file-code"></i> ${escapeHtml(dto.name)}</h2>
                    ${dto.description ? `<p>${escapeHtml(dto.description)}</p>` : ''}
                </div>
                <div class="detail-stats">
                    <span class="stat-badge">${dto.fields?.length || 0} fields</span>
                </div>
            </div>
        `;

        document.getElementById('modelWsBody').innerHTML = `
            <div class="detail-content">
                <table class="compact-table">
                    <thead>
                        <tr>
                            <th>Field</th>
                            <th>Type</th>
                            <th>Description</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${fieldsHtml}
                    </tbody>
                </table>
            </div>
        `;
    }

    // New function to render enum details
    function renderEnumDetails(enumData) {
        let valuesHtml = '';
        if (enumData.values && enumData.values.length > 0) {
            valuesHtml = enumData.values.map(value => `
                <tr>
                    <td class="enum-name-cell"><code>${escapeHtml(value.name || '')}</code></td>
                    <td class="enum-value-cell"><span class="enum-value-badge">${escapeHtml(value.value || '')}</span></td>
                    <td class="enum-desc-cell">${value.description ?
                        escapeHtml(value.description) : '-'}</td>
                </tr>
            `).join('');
        } else {
            valuesHtml = '<tr><td colspan="3" class="text-center">No values defined</td></tr>';
        }

        document.getElementById('modelWsHeader').innerHTML = `
            <div class="detail-header enum-header">
                <div class="detail-title">
                    <h2><i class="fas fa-list-ul"></i> ${escapeHtml(enumData.name)}</h2>
                    ${enumData.description ? `<p>${escapeHtml(enumData.description)}</p>` : ''}
                </div>
                <div class="detail-stats">
                    <span class="stat-badge">${enumData.values?.length || 0} values</span>
                </div>
            </div>
        `;

        document.getElementById('modelWsBody').innerHTML = `
            <div class="detail-content">
                <table class="compact-table">
                    <thead>
                        <tr><th>Name</th><th>Value</th><th>Description</th></tr>
                    </thead>
                    <tbody>${valuesHtml}</tbody>
                </table>
            </div>
        `;
    }

    // ==================== RELEASE NOTES ====================
    function toggleReleaseNotes() {
        const drawer = document.getElementById('releaseDrawer');
        if (drawer) {
            drawer.classList.toggle('open');
        }
    }

    function renderPlainTextReleaseNotes(text) {
        const releaseBody = document.getElementById('releaseBody');
        if (!releaseBody) return;

        releaseBody.innerHTML = `<pre class="release-pre">${escapeHtml(text)}</pre>`;
    }

    // ==================== STATS UPDATE ====================
    function updateStats() {
        const cntEntities = document.getElementById('cnt-entities');
        const cntDtos = document.getElementById('cnt-dtos');
        const cntEnums = document.getElementById('cnt-enums');

        if (cntEntities) cntEntities.textContent = allEntities.length;
        if (cntDtos) cntDtos.textContent = allDtos.length;
        if (cntEnums) cntEnums.textContent = allEnums.length;
    }

    // ==================== UTILITY FUNCTIONS ====================
    function escapeHtml(unsafe) {
        if (!unsafe)
            return '';
        return unsafe
                .replace(/&/g, "&amp;")
                .replace(/</g, "&lt;")
                .replace(/>/g, "&gt;")
                .replace(/"/g, "&quot;")
                .replace(/'/g, "&#039;");
    }

    function refreshData() {
        loadEntities();
        loadDtos();
        loadEnums();
        loadReleaseNotes();
    }

    function closeModal() {
        modal.classList.remove('show');
    }

    // Public API
    return {
        init: init,
        showModelDetails: showModelDetails,
        toggleRelease: toggleReleaseNotes,
        refreshData: refreshData
    };
})();

// Auto-initialize
document.addEventListener('DOMContentLoaded', () => ModelModule.init());

// Expose ModelPage for global access
window.ModelPage = ModelModule;