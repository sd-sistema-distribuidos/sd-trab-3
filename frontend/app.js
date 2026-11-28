'use strict';

/*
 * Interface do registro de imóveis. Todas as chamadas usam caminhos relativos
 * (/api/...) e passam pelo HAProxy, que alterna entre WEB-01 e WEB-02.
 */

const $ = (sel, root = document) => root.querySelector(sel);

// ------------------------------------------------------------------ utilidades

function esc(value) {
    return String(value ?? '').replace(/[&<>"']/g, c => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    })[c]);
}

function fmtData(iso) {
    if (!iso) return '—';
    const d = new Date(iso);
    return isNaN(d) ? esc(iso) : d.toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'medium' });
}

function shortHash(hash) {
    return hash && hash.length > 16 ? `${hash.slice(0, 10)}…${hash.slice(-6)}` : (hash ?? '—');
}

/** Cor fixa por instância (WEB-01 → s0, WEB-02 → s1...), para a alternância ficar visível. */
function serverChip(name) {
    if (!name) return '<span class="server-chip">?</span>';
    const n = parseInt(name.match(/(\d+)$/)?.[1] ?? '', 10);
    const cor = Number.isNaN(n) ? [...name].reduce((a, c) => a + c.charCodeAt(0), 0) % 4 : (n - 1 + 4) % 4;
    return `<span class="server-chip s${cor}">${esc(name)}</span>`;
}

// ------------------------------------------------------------------ API + RF07

class ApiError extends Error {
    constructor(status, title, detail) {
        super(title);
        this.status = status;
        this.title = title;
        this.detail = detail;
    }
}

async function api(method, path, body) {
    let res;
    try {
        res = await fetch(path, {
            method,
            cache: 'no-store',
            headers: body ? { 'Content-Type': 'application/json' } : {},
            body: body ? JSON.stringify(body) : undefined
        });
    } catch (e) {
        logRequest(method, path, 0, null);
        throw new ApiError(0, 'Sem conexão com o sistema',
            'Não foi possível contatar o balanceador (HAProxy). Verifique se o cluster está em execução.');
    }

    let data = null;
    try { data = await res.json(); } catch { /* corpo não é JSON (ex.: página de erro do HAProxy) */ }

    const servidor = res.headers.get('X-Server-Name') || data?.servidor || null;
    logRequest(method, path, res.status, servidor);
    if (servidor) showServer(servidor);

    if (!res.ok) throw toApiError(res.status, data, servidor);
    return data;
}

function toApiError(status, data, servidor) {
    const message = data?.error;
    if (status === 503 && !servidor) {
        return new ApiError(status, 'Nenhuma instância da aplicação web disponível',
            'O HAProxy não encontrou WEB-01 nem WEB-02 ativos.');
    }
    if (status === 503 && /escrita bloqueada/i.test(message ?? '')) {
        return new ApiError(status, 'Escrita bloqueada',
            `${message}. O registro NÃO foi gravado. São necessários o coordenador e pelo menos uma réplica ativos.`);
    }
    if (status === 503 && /nenhum nó/i.test(message ?? '')) {
        return new ApiError(status, 'Nenhum nó da blockchain disponível',
            `${message}. A consulta está bloqueada até que algum nó volte a responder.`);
    }
    if (status === 404) return new ApiError(status, 'Não encontrado', message ?? 'Recurso não encontrado.');
    if (status === 409) return new ApiError(status, 'Operação recusada', message);
    if (status === 400) return new ApiError(status, 'Dados inválidos', message);
    return new ApiError(status, `Erro ${status}`, message ?? 'Falha inesperada.');
}

function showServer(name) {
    const banner = $('#server-banner');
    banner.innerHTML = `Requisição atendida pelo servidor ${serverChip(name)}`;
    banner.classList.remove('flash');
    void banner.offsetWidth; // reinicia a animação
    banner.classList.add('flash');
}

const MAX_LOG = 12;
function logRequest(method, path, status, servidor) {
    const li = document.createElement('li');
    const ok = status >= 200 && status < 400;
    li.innerHTML = `
        <span class="time">${new Date().toLocaleTimeString('pt-BR')}</span>
        <span class="${ok ? 'code-ok' : 'code-err'}">${status || '—'}</span>
        <span class="path">${esc(method)} ${esc(path)}</span>
        ${servidor ? serverChip(servidor) : '<span class="code-err">sem resposta</span>'}`;
    const log = $('#request-log');
    log.prepend(li);
    while (log.children.length > MAX_LOG) log.lastElementChild.remove();
}

// ------------------------------------------------------------------ mensagens

function showMsg(id, kind, title, detail) {
    $(id).className = `msg ${kind}`;
    $(id).innerHTML = `<strong>${esc(title)}</strong>${detail ? `<span class="detail">${esc(detail)}</span>` : ''}`;
}

function clearMsg(id) {
    $(id).className = 'msg';
    $(id).innerHTML = '';
}

function showError(id, err) {
    const kind = err.status === 503 ? 'warn' : 'err';
    showMsg(id, kind, err.title ?? 'Erro', err.detail ?? err.message);
}

/** Desabilita o botão durante a chamada e trata erros na caixa de mensagem da seção. */
async function run(button, msgId, fn) {
    if (button) button.disabled = true;
    try {
        await fn();
    } catch (err) {
        showError(msgId, err);
    } finally {
        if (button) button.disabled = false;
    }
}

// ------------------------------------------------------------------ abas

const loaders = {
    listagem: () => carregarImoveis(),
    transferencia: () => atualizarIds(),
    historico: () => atualizarIds(),
    blockchain: () => carregarBlockchain(),
    integridade: () => verificarIntegridade(),
    nos: () => carregarNos()
};

const ABAS = ['cadastro', 'listagem', 'transferencia', 'historico', 'blockchain', 'integridade', 'nos'];

function abrirAba(nome) {
    if (!ABAS.includes(nome)) nome = 'cadastro';
    history.replaceState(null, '', `#${nome}`);
    document.querySelectorAll('.tabs button').forEach(b => b.classList.toggle('active', b.dataset.tab === nome));
    document.querySelectorAll('.panel').forEach(p => p.classList.toggle('active', p.id === `tab-${nome}`));
    if (nome !== 'nos') pararAutoNos();
    loaders[nome]?.();
}

document.querySelectorAll('.tabs button').forEach(b => b.addEventListener('click', () => abrirAba(b.dataset.tab)));

// ------------------------------------------------------------------ RF01 cadastro

$('#form-cadastro').addEventListener('submit', e => {
    e.preventDefault();
    const form = e.target;
    const dados = Object.fromEntries(new FormData(form));
    clearMsg('#msg-cadastro');
    run(form.querySelector('button'), '#msg-cadastro', async () => {
        const r = await api('POST', '/api/imoveis', dados);
        showMsg('#msg-cadastro', 'ok', `Imóvel ${r.imovel.id} cadastrado no bloco #${r.bloco.index}`,
            `Registrado em ${fmtData(r.bloco.timestamp)} · confirmado por ${r.confirmacoes} nós · hash ${shortHash(r.bloco.hash)}`);
        form.reset();
        form.elements.id.focus();
    });
});

// ------------------------------------------------------------------ RF02 listagem

let ultimosIds = [];

async function buscarImoveis() {
    const r = await api('GET', '/api/imoveis');
    ultimosIds = r.imoveis.map(i => i.id);
    $('#ids-imoveis').innerHTML = ultimosIds.map(id => `<option value="${esc(id)}">`).join('');
    return r.imoveis;
}

function carregarImoveis() {
    clearMsg('#msg-listagem');
    return run($('#btn-listar'), '#msg-listagem', async () => {
        const imoveis = await buscarImoveis();
        $('#lista-imoveis').innerHTML = imoveis.length === 0
            ? '<tr><td colspan="6" class="empty">Nenhum imóvel cadastrado.</td></tr>'
            : imoveis.map(i => `
                <tr>
                    <td class="mono nowrap">${esc(i.id)}</td>
                    <td>${esc(i.endereco)}</td>
                    <td><strong>${esc(i.proprietario)}</strong></td>
                    <td class="nowrap">${fmtData(i.cadastradoEm)}</td>
                    <td class="nowrap">${fmtData(i.atualizadoEm)}</td>
                    <td class="nowrap">
                        <button class="link" data-acao="transferir" data-id="${esc(i.id)}">Transferir</button>
                        <button class="link" data-acao="historico" data-id="${esc(i.id)}">Histórico</button>
                    </td>
                </tr>`).join('');
    });
}

$('#btn-listar').addEventListener('click', carregarImoveis);

$('#lista-imoveis').addEventListener('click', e => {
    const btn = e.target.closest('button[data-acao]');
    if (!btn) return;
    if (btn.dataset.acao === 'transferir') {
        abrirAba('transferencia');
        $('#form-transferencia').elements.id.value = btn.dataset.id;
        $('#form-transferencia').elements.novoProprietario.focus();
    } else {
        abrirAba('historico');
        $('#form-historico').elements.id.value = btn.dataset.id;
        consultarHistorico(btn.dataset.id);
    }
});

/** Preenche as sugestões de ID nos formulários sem poluir a tela com erros. */
function atualizarIds() {
    buscarImoveis().catch(() => { /* sugestões são opcionais */ });
}

// ------------------------------------------------------------------ RF03 transferência

$('#form-transferencia').addEventListener('submit', e => {
    e.preventDefault();
    const form = e.target;
    const id = form.elements.id.value.trim();
    const novoProprietario = form.elements.novoProprietario.value;
    clearMsg('#msg-transferencia');
    run(form.querySelector('button'), '#msg-transferencia', async () => {
        const r = await api('POST', `/api/imoveis/${encodeURIComponent(id)}/transferencias`, { novoProprietario });
        showMsg('#msg-transferencia', 'ok',
            `Imóvel ${r.imovel.id} transferido de ${r.bloco.data.proprietarioAnterior} para ${r.imovel.proprietario}`,
            `Bloco #${r.bloco.index} · ${fmtData(r.bloco.timestamp)} · confirmado por ${r.confirmacoes} nós`);
        form.elements.novoProprietario.value = '';
    });
});

// ------------------------------------------------------------------ RF04 histórico

$('#form-historico').addEventListener('submit', e => {
    e.preventDefault();
    consultarHistorico(e.target.elements.id.value.trim());
});

function consultarHistorico(id) {
    clearMsg('#msg-historico');
    $('#historico').innerHTML = '';
    return run($('#form-historico button'), '#msg-historico', async () => {
        const h = await api('GET', `/api/imoveis/${encodeURIComponent(id)}/historico`);
        const ultimo = h.registros.length - 1;
        $('#historico').innerHTML = `
            <p>Proprietário atual de <span class="mono">${esc(h.imovelId)}</span>: <strong>${esc(h.proprietarioAtual)}</strong>
               · ${h.registros.length} registro(s) na blockchain</p>
            <ol class="timeline">
                ${h.registros.map((r, i) => `
                    <li class="${i === ultimo ? 'atual' : ''}">
                        <div><span class="tag ${esc(r.operacao)}">${esc(r.operacao)}</span>
                             <span class="when">${fmtData(r.timestamp)} · bloco #${r.bloco}</span></div>
                        <div class="who">${r.proprietarioAnterior
                            ? `${esc(r.proprietarioAnterior)} → ${esc(r.proprietario)}`
                            : esc(r.proprietario)}</div>
                        <div class="when">${esc(r.endereco)} · hash <span class="mono" title="${esc(r.hash)}">${esc(shortHash(r.hash))}</span></div>
                    </li>`).join('')}
            </ol>`;
    });
}

// ------------------------------------------------------------------ RF05 blockchain

function carregarBlockchain() {
    clearMsg('#msg-blockchain');
    return run($('#btn-blockchain'), '#msg-blockchain', async () => {
        const bc = await api('GET', '/api/blockchain');
        $('#blockchain-meta').innerHTML =
            `${bc.blocos.length} bloco(s) · altura ${bc.altura} · lido de <span class="mono">${esc(bc.no)}</span>`;
        $('#blocos').innerHTML = bc.blocos.map((b, i) => `
            <article class="block">
                <div class="block-head">
                    <span class="idx">Bloco #${b.index}</span>
                    <span class="tag ${b.data ? esc(b.data.operacao) : 'GENESE'}">${b.data ? esc(b.data.operacao) : 'GÊNESE'}</span>
                    <span class="when">${fmtData(b.timestamp)}</span>
                </div>
                <dl>
                    ${b.data ? `
                        <dt>Imóvel</dt><dd class="mono">${esc(b.data.imovelId)}</dd>
                        <dt>Endereço</dt><dd>${esc(b.data.endereco)}</dd>
                        <dt>Proprietário</dt><dd>${esc(b.data.proprietario)}</dd>
                        ${b.data.proprietarioAnterior ? `<dt>Anterior</dt><dd>${esc(b.data.proprietarioAnterior)}</dd>` : ''}
                    ` : '<dt>Dados</dt><dd>—</dd>'}
                    <dt>previousHash</dt><dd class="mono">${esc(b.previousHash)}</dd>
                    <dt>hash</dt><dd class="mono">${esc(b.hash)}</dd>
                </dl>
            </article>
            ${i > 0 ? `<div class="link-arrow">▼ previousHash aponta para o bloco #${bc.blocos[i - 1].index}</div>` : ''}`).reverse().join('');
    });
}

$('#btn-blockchain').addEventListener('click', carregarBlockchain);

// ------------------------------------------------------------------ RF06 integridade

function verificarIntegridade() {
    clearMsg('#msg-integridade');
    $('#integridade').innerHTML = '';
    return run($('#btn-integridade'), '#msg-integridade', async () => {
        const r = await api('GET', '/api/blockchain/integridade');
        $('#integridade').innerHTML = `
            <div class="verdict ${r.valida ? 'ok' : 'err'}">
                ${r.valida
                    ? `✔ Blockchain íntegra em todos os ${r.nosVerificados} nó(s) verificados`
                    : '✘ Blockchain INVÁLIDA: há bloco alterado sem a atualização correspondente dos hashes'}
            </div>
            <div class="nodes">
                ${r.nos.map(n => {
                    const cls = !n.disponivel ? 'down' : (n.valida ? '' : 'invalid');
                    const status = !n.disponivel
                        ? '<span class="status err">Indisponível (não verificado)</span>'
                        : n.valida
                            ? '<span class="status ok">Cadeia válida</span>'
                            : '<span class="status warn">Cadeia inválida</span>';
                    return `
                        <div class="node ${cls}">
                            <h3>${esc(n.no)}</h3>
                            ${status}
                            <dl>
                                <dt>URL</dt><dd class="mono">${esc(n.url)}</dd>
                                ${n.disponivel && !n.valida ? `
                                    ${n.blocoInvalido != null ? `<dt>Bloco</dt><dd>#${n.blocoInvalido}</dd>` : ''}
                                    <dt>Motivo</dt><dd>${esc(n.motivo)}</dd>` : ''}
                            </dl>
                        </div>`;
                }).join('')}
            </div>`;
    });
}

$('#btn-integridade').addEventListener('click', verificarIntegridade);

// ------------------------------------------------------------------ RF08 nós

function carregarNos() {
    return run($('#btn-nos'), '#msg-nos', async () => {
        const r = await api('GET', '/api/nos');
        clearMsg('#msg-nos');
        if (r.disponiveis < r.total) {
            showMsg('#msg-nos', 'warn', `${r.disponiveis} de ${r.total} nós disponíveis`,
                r.nos.find(n => n.coordenador && !n.disponivel)
                    ? 'O coordenador está fora do ar: novas escritas ficam bloqueadas; leituras seguem pelas réplicas.'
                    : null);
        }
        $('#nos').innerHTML = r.nos.map(n => {
            const cls = !n.disponivel ? 'down' : (n.valida === false ? 'invalid' : '');
            return `
                <div class="node ${cls}">
                    <h3>${esc(n.no)} ${n.coordenador ? '<span class="tag">coordenador</span>' : ''}</h3>
                    ${n.disponivel
                        ? '<span class="status ok">● Disponível</span>'
                        : '<span class="status err">● Indisponível</span>'}
                    <dl>
                        <dt>URL</dt><dd class="mono">${esc(n.url)}</dd>
                        ${n.disponivel ? `
                            <dt>Papel</dt><dd>${n.papel === 'COORDINATOR' ? 'Coordenador' : n.papel === 'REPLICA' ? 'Réplica' : esc(n.papel)}</dd>
                            <dt>Altura</dt><dd>${n.altura ?? '—'}</dd>
                            <dt>Último hash</dt><dd class="mono" title="${esc(n.ultimoHash)}">${esc(shortHash(n.ultimoHash))}</dd>
                            <dt>Cadeia</dt><dd>${n.valida
                                ? '<span class="status ok">válida</span>'
                                : '<span class="status warn">inválida</span>'}</dd>
                        ` : ''}
                    </dl>
                </div>`;
        }).join('');
    });
}

let autoNosTimer = null;

function pararAutoNos() {
    clearInterval(autoNosTimer);
    autoNosTimer = null;
    $('#auto-nos').checked = false;
}

$('#btn-nos').addEventListener('click', carregarNos);
$('#auto-nos').addEventListener('change', e => {
    if (e.target.checked) {
        autoNosTimer = setInterval(carregarNos, 3000);
    } else {
        pararAutoNos();
    }
});

// ------------------------------------------------------------------ início

window.addEventListener('hashchange', () => abrirAba(location.hash.slice(1)));
abrirAba(location.hash.slice(1));
