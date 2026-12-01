import { initCommon, setRefresh } from './common.js';
import { initRoutes, loadRoutes, refreshOpenRoute } from './routes.js';
import { initLocations, loadLocations } from './locations.js';
import { initOperations } from './operations.js';
import { initValidation } from './validation.js';

const errorContainer = document.querySelector('#appError');
function showError(error) {
    const container = document.querySelector('#routesError') ?? errorContainer;
    container.textContent = error.message;
}

let refreshPending = false;
let refreshPromise = null;
function refreshAll() {
    refreshPending = true;
    if (!refreshPromise) {
        refreshPromise = (async () => {
            while (refreshPending) {
                refreshPending = false;
                const results = await Promise.allSettled([
                    loadLocations(),
                    (async () => {
                        try {
                            await refreshOpenRoute();
                        } finally {
                            await loadRoutes();
                        }
                    })()
                ]);
                const failure = results.find(result => result.status === 'rejected');
                if (failure) showError(failure.reason);
            }
            errorContainer.textContent = '';
        })().finally(() => { refreshPromise = null; });
    }
    return refreshPromise;
}

function connectUpdates() {
    const url = new URL('updates', document.baseURI);
    url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:';
    const socket = new WebSocket(url);
    socket.addEventListener('open', () => refreshAll().catch(showError));
    socket.addEventListener('message', () => refreshAll().catch(showError));
    socket.addEventListener('close', () => setTimeout(connectUpdates, 2000));
}

async function start() {
    async function loadImports() {
        const response = await fetch('api/imports');
        if (!response.ok) throw new Error('Не удалось загрузить историю импорта');
        const rows = await response.json();
        const tbody = document.querySelector('#importHistory');
        tbody.replaceChildren();
        for (const item of rows) {
            const tr = document.createElement('tr');
            for (const value of [item.id, item.status, item.user, item.addedCount, item.startedAt, item.error]) {
                const td = document.createElement('td'); td.textContent = value ?? '—'; tr.appendChild(td);
            }
            tbody.appendChild(tr);
        }
    }
    document.querySelector('#loadImports').addEventListener('click', () => loadImports().catch(showError));
    document.querySelector('#importForm').addEventListener('submit', async event => {
        event.preventDefault();
        const result = document.querySelector('#importResult');
        try {
            const file = document.querySelector('#importFile').files[0];
            if (file.size > 1000000) throw new Error('Размер файла не должен превышать 1 МБ');
            const response = await fetch('api/routes/import', {
                method: 'POST', headers: { 'Content-Type': 'application/json' }, body: await file.text()
            });
            const body = await response.json();
            if (!response.ok) throw new Error(body.message || 'Ошибка импорта');
            result.textContent = `Добавлено маршрутов: ${body.added}`;
            await refreshAll();
        } catch (error) { result.textContent = error.message; }
        finally { loadImports().catch(showError); }
    });
    const fragments = await Promise.all(['routes', 'locations', 'operations'].map(async name => {
        const response = await fetch(`sections/${name}.html`);
        if (!response.ok) throw new Error(`Не удалось загрузить раздел ${name}.`);
        return response.text();
    }));
    document.querySelector('#views').innerHTML = fragments.join('\n');
    initCommon();
    initValidation();
    initRoutes();
    initLocations();
    initOperations();
    setRefresh(refreshAll);
    document.querySelectorAll('nav button').forEach(button => {
        button.addEventListener('click', () => {
            document.querySelectorAll('nav button').forEach(btn => btn.classList.toggle('active', btn === button));
            document.querySelectorAll('main > section').forEach(section => {
                section.classList.toggle('hidden', section.id !== `${button.dataset.view}View`);
            });
        });
    });
    connectUpdates();
    await refreshAll();
}

start().catch(showError);
