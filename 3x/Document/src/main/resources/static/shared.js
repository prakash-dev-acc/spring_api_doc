/* ============================================================
 shared.js — Common utilities across all pages
 ============================================================ */

window.RealmUtils = (function () {

    // ---- HTML Escape ----
    function esc(s) {
        if (s == null)
            return '';
        return String(s)
                .replace(/&/g, '&amp;')
                .replace(/</g, '&lt;')
                .replace(/>/g, '&gt;')
                .replace(/"/g, '&quot;')
                .replace(/'/g, '&#039;');
    }

    // ---- Toast Notification ----
    function getToastContainer() {
        let c = document.getElementById('__toast_container');
        if (!c) {
            c = document.createElement('div');
            c.id = '__toast_container';
            c.className = 'toast-container';
            document.body.appendChild(c);
        }
        return c;
    }

    function toast(msg, type = 'success', duration = 3000) {
        const container = getToastContainer();
        const t = document.createElement('div');
        t.className = `toast ${type}`;
        const icon = type === 'success' ? 'fa-check-circle' : 'fa-exclamation-circle';
        t.innerHTML = `<i class="fas ${icon}"></i> ${esc(msg)}`;
        container.appendChild(t);
        setTimeout(() => {
            t.style.opacity = '0';
            t.style.transform = 'translateY(8px)';
            t.style.transition = 'all 0.3s';
            setTimeout(() => t.remove(), 300);
        }, duration);
    }

    // ---- Copy to Clipboard ----
    function copy(text, label = 'Copied') {
        navigator.clipboard.writeText(text).then(() => toast(label + ' to clipboard'));
    }

    // ---- Method CSS class ----
    function methodClass(method) {
        return (method || 'get').toLowerCase();
    }

    // ---- Format JSON ----
    function formatJson(str) {
        try {
            return JSON.stringify(JSON.parse(str), null, 2);
        } catch (e) {
            return str;
        }
    }

    // ---- Group APIs ----
    function groupApis(apis) {
        const groups = {};
        apis.forEach(api => {
            // Use groupName from ApiMeta (should always be present)
            const g = api.groupName && api.groupName.trim() ? api.groupName : 'Ungrouped';
            if (!groups[g])
                groups[g] = [];
            groups[g].push(api);
        });
        // Sort group names alphabetically
        const sorted = {};
        Object.keys(groups).sort().forEach(k => {
            sorted[k] = groups[k];
        });
        return sorted;
    }

    return {esc, toast, copy, methodClass, formatJson, groupApis};
})();

/* ============================================================
   THEME TOGGLE FUNCTIONALITY
   ============================================================ */

// Initialize theme on page load
(function() {
    const savedTheme = localStorage.getItem('x_doc_api_theme') || 'light';
    applyTheme(savedTheme);
})();

function toggleTheme() {
    const currentTheme = document.documentElement.getAttribute('data-theme') || 'light';
    const newTheme = currentTheme === 'light' ? 'dark' : 'light';
    applyTheme(newTheme);
    localStorage.setItem('x_doc_api_theme', newTheme);
}

document.getElementById('colorPickerBtn')?.addEventListener('click', () => {
    const dropdown = document.getElementById('colorPickerDropdown');
    dropdown.style.display = dropdown.style.display === 'none' ? 'flex' : 'none';
});

document.querySelectorAll('.color-swatch').forEach(swatch => {
    swatch.addEventListener('click', () => {
        const color = swatch.dataset.color;
        document.documentElement.setAttribute('data-color', color);
        localStorage.setItem('preferredColor', color);
        document.getElementById('colorPickerDropdown').style.display = 'none';
    });
});

// On page load, apply saved preference (overrides server-rendered default)
const savedColor = localStorage.getItem('preferredColor');
if (savedColor) {
    document.documentElement.setAttribute('data-color', savedColor);
}

function applyTheme(theme) {
    document.documentElement.setAttribute('data-theme', theme);
}

/* ============================================================
   PDF DOWNLOAD FUNCTIONALITY
   ============================================================ */

/**
 * Download API documentation as PDF
 */
window.downloadDocumentationPdf = async function () {
    try {
        // Show loading state
        const btn = document.getElementById('downloadPdfBtn');
        const originalContent = btn.innerHTML;
        btn.disabled = true;
        btn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Generating PDF...';

        // Fetch PDF from server
        const response = await fetch('./docs/download/pdf');

        if (!response.ok) {
            throw new Error(`HTTP error! status: ${response.status}`);
        }

        // Convert response to blob
        const blob = await response.blob();

        // Create download link
        const url = window.URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = 'API_Documentation.pdf';

        // Trigger download
        document.body.appendChild(link);
        link.click();

        // Cleanup
        document.body.removeChild(link);
        window.URL.revokeObjectURL(url);

        // Show success toast
        RealmUtils.toast('PDF downloaded successfully!', 'success');

        // Reset button
        btn.disabled = false;
        btn.innerHTML = originalContent;

    } catch (error) {
        console.error('Error downloading PDF:', error);

        // Show error toast
        RealmUtils.toast('Failed to download PDF: ' + error.message, 'error', 5000);

        // Reset button
        const btn = document.getElementById('downloadPdfBtn');
        btn.disabled = false;
        btn.innerHTML = '<i class="fas fa-download"></i> Download PDF';
    }
};



