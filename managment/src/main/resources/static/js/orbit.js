/*
 * Orbit shared behaviour (loaded deferred on every page via fragments/head.html).
 *  - Theme toggle: [data-theme-toggle] buttons cycle System -> Light -> Dark.
 *  - Password reveal: [data-reveal="<inputId>"] buttons show / hide a password field.
 *  - Caps Lock hint: password inputs with data-caps-hint="<hintId>" announce Caps Lock.
 *  - Mobile navigation: [data-nav-open] / [data-nav-close] toggle the sidebar.
 */
(function () {
    'use strict';

    var root = document.documentElement;
    var THEME_KEY = 'orbit.theme';
    var ORDER = ['system', 'light', 'dark'];
    var LABELS = { system: 'System theme', light: 'Light theme', dark: 'Dark theme' };
    var ICONS = { system: 'ph-circle-half', light: 'ph-sun', dark: 'ph-moon' };

    function readTheme() {
        try {
            var t = localStorage.getItem(THEME_KEY);
            return t === 'light' || t === 'dark' ? t : 'system';
        } catch (e) {
            return 'system';
        }
    }

    function applyTheme(mode) {
        if (mode === 'system') {
            root.removeAttribute('data-theme');
        } else {
            root.setAttribute('data-theme', mode);
        }
        try {
            if (mode === 'system') { localStorage.removeItem(THEME_KEY); } else { localStorage.setItem(THEME_KEY, mode); }
        } catch (e) { /* storage unavailable: the choice lasts for this page only */ }
        syncThemeButtons(mode);
    }

    function syncThemeButtons(mode) {
        document.querySelectorAll('[data-theme-toggle]').forEach(function (btn) {
            var next = ORDER[(ORDER.indexOf(mode) + 1) % ORDER.length];
            btn.setAttribute('aria-label', LABELS[mode] + '. Switch to ' + LABELS[next].toLowerCase());
            btn.setAttribute('title', LABELS[mode]);
            var icon = btn.querySelector('i');
            if (icon) { icon.className = 'ph ' + ICONS[mode]; }
            var text = btn.querySelector('[data-theme-label]');
            if (text) { text.textContent = LABELS[mode].replace(' theme', ''); }
        });
    }

    function initTheme() {
        syncThemeButtons(readTheme());
        document.querySelectorAll('[data-theme-toggle]').forEach(function (btn) {
            btn.addEventListener('click', function () {
                var current = readTheme();
                applyTheme(ORDER[(ORDER.indexOf(current) + 1) % ORDER.length]);
            });
        });
    }

    function initPasswordReveal() {
        document.querySelectorAll('[data-reveal]').forEach(function (btn) {
            var input = document.getElementById(btn.getAttribute('data-reveal'));
            if (!input) return;
            btn.setAttribute('aria-pressed', 'false');
            btn.setAttribute('aria-label', 'Show password');
            btn.addEventListener('click', function () {
                var show = input.type === 'password';
                var start = input.selectionStart, end = input.selectionEnd;
                input.type = show ? 'text' : 'password';
                btn.setAttribute('aria-pressed', show ? 'true' : 'false');
                btn.setAttribute('aria-label', show ? 'Hide password' : 'Show password');
                var icon = btn.querySelector('i');
                if (icon) { icon.className = 'ph ' + (show ? 'ph-eye-slash' : 'ph-eye'); }
                input.focus({ preventScroll: true });
                try { input.setSelectionRange(start, end); } catch (e) { /* some input types disallow selection */ }
            });
        });
    }

    function initCapsLock() {
        document.querySelectorAll('input[data-caps-hint]').forEach(function (input) {
            var hint = document.getElementById(input.getAttribute('data-caps-hint'));
            if (!hint) return;
            function check(e) {
                if (!e.getModifierState) return;
                hint.hidden = !e.getModifierState('CapsLock');
            }
            input.addEventListener('keydown', check);
            input.addEventListener('keyup', check);
            input.addEventListener('blur', function () { hint.hidden = true; });
        });
    }

    function initNav() {
        var sidebar = document.getElementById('appSidebar');
        if (!sidebar) return;
        var scrim = document.querySelector('.sidebar-scrim');
        var opener = document.querySelector('[data-nav-open]');
        function setOpen(open) {
            sidebar.classList.toggle('open', open);
            if (scrim) scrim.classList.toggle('open', open);
            if (opener) opener.setAttribute('aria-expanded', open ? 'true' : 'false');
            if (open) {
                var first = sidebar.querySelector('a, button');
                if (first) first.focus();
            } else if (opener && sidebar.contains(document.activeElement)) {
                opener.focus();
            }
        }
        if (opener) opener.addEventListener('click', function () { setOpen(true); });
        document.querySelectorAll('[data-nav-close]').forEach(function (el) {
            el.addEventListener('click', function () { setOpen(false); });
        });
        document.addEventListener('keydown', function (e) {
            if (e.key === 'Escape' && sidebar.classList.contains('open')) setOpen(false);
        });
    }

    initTheme();
    initPasswordReveal();
    initCapsLock();
    initNav();
})();
