const el = id => document.getElementById(id);
const moeda = centavos => new Intl.NumberFormat('pt-BR', {
  style: 'currency', currency: 'BRL'
}).format(centavos / 100);
const dialogo = el('sacola');
const formulario = el('pedido');
const carrinho = new Map();
let produtos = [];
let frete = 0;
let categoria = 'Todos';
let protocolo;
let enviando = false;

function elemento(tag, texto, classe) {
  const no = document.createElement(tag);
  if (texto) no.textContent = texto;
  if (classe) no.className = classe;
  return no;
}

function botao(texto, acao, classe) {
  const no = elemento('button', texto, classe);
  no.type = 'button';
  no.addEventListener('click', acao);
  return no;
}

async function carregarCatalogo() {
  try {
    const resposta = await fetch('/api/produtos');
    if (!resposta.ok) throw new Error();
    ({ produtos, frete } = await resposta.json());
    for (const [id, quantidade] of carrinho) {
      const disponivel = produtos.find(produto => produto.id === id)?.estoque ?? 0;
      if (!disponivel) carrinho.delete(id);
      else carrinho.set(id, Math.min(quantidade, disponivel));
    }
    renderizarCatalogo();
    renderizarSacola();
  } catch {
    el('status').textContent = 'Não foi possível carregar o catálogo. Atualize a página para tentar novamente.';
  }
}

function renderizarCatalogo() {
  const categorias = ['Todos', ...new Set(produtos.map(produto => produto.categoria))];
  el('categorias').replaceChildren(...categorias.map(nome => {
    const filtro = botao(nome, () => {
      categoria = nome;
      renderizarCatalogo();
      [...el('categorias').children].find(no => no.textContent === nome)?.focus();
    });
    filtro.setAttribute('aria-pressed', String(categoria === nome));
    return filtro;
  }));
  const normalizar = valor => valor.toLowerCase().normalize('NFD').replace(/\p{Diacritic}/gu, '');
  const termo = normalizar(el('busca').value.trim());
  const visiveis = produtos.filter(produto =>
    (categoria === 'Todos' || categoria === produto.categoria) &&
    normalizar(produto.nome + ' ' + produto.descricao).includes(termo));
  el('grade').replaceChildren(...visiveis.map(cartao));
  el('status').textContent = visiveis.length ? '' : 'Nenhum produto encontrado.';
}

function cartao(produto) {
  const artigo = elemento('article', '', 'produto');
  const corpo = elemento('div', '', 'produto-corpo');
  const acoes = elemento('div', '', 'produto-acao');
  const adicionar = botao(produto.estoque ? '+ Adicionar' : 'Esgotado', () => alterar(produto, 1), 'adicionar');
  adicionar.disabled = produto.estoque === 0;
  adicionar.setAttribute('aria-label', produto.estoque ? 'Adicionar ' + produto.nome : produto.nome + ' esgotado');
  acoes.append(elemento('strong', moeda(produto.preco), 'preco'), adicionar);
  corpo.append(elemento('h3', produto.nome), elemento('p', produto.descricao), acoes);
  artigo.append(corpo);
  return artigo;
}

function alterar(produto, delta) {
  if (enviando) return;
  const quantidade = (carrinho.get(produto.id) ?? 0) + delta;
  if (quantidade > produto.estoque || quantidade > 99) {
    el('aviso').textContent = 'Limite disponível para ' + produto.nome + ' atingido.';
    return;
  }
  if (quantidade <= 0) carrinho.delete(produto.id);
  else carrinho.set(produto.id, quantidade);
  protocolo = undefined;
  el('mensagem').textContent = '';
  delete el('mensagem').dataset.confirmacao;
  el('aviso').textContent = produto.nome + ' na sacola: ' + Math.max(0, quantidade);
  renderizarSacola();
}

function renderizarSacola() {
  let subtotal = 0;
  let unidades = 0;
  const linhas = [];
  const controleAtivo = document.activeElement?.getAttribute('aria-label');
  for (const [id, quantidade] of carrinho) {
    const produto = produtos.find(item => item.id === id);
    subtotal += produto.preco * quantidade;
    unidades += quantidade;
    const linha = elemento('div', '', 'linha');
    const nome = elemento('div', produto.nome);
    nome.append(elemento('small', moeda(produto.preco * quantidade)));
    const controles = elemento('div', '', 'quantidade');
    const menos = botao('−', () => alterar(produto, -1));
    const mais = botao('+', () => alterar(produto, 1));
    menos.setAttribute('aria-label', 'Diminuir ' + produto.nome);
    mais.setAttribute('aria-label', 'Aumentar ' + produto.nome);
    menos.disabled = enviando;
    mais.disabled = enviando || quantidade >= Math.min(produto.estoque, 99);
    controles.append(menos, elemento('span', String(quantidade)), mais);
    linha.append(nome, controles);
    linhas.push(linha);
  }
  el('contagem').textContent = String(unidades);
  const confirmacao = el('mensagem').dataset.confirmacao;
  el('itens').replaceChildren(...(linhas.length || confirmacao ? linhas : [elemento('p', 'Sua sacola está vazia.')]));
  const resumo = [];
  if (linhas.length) {
    for (const [titulo, valor] of [['Subtotal', subtotal], ['Entrega', frete], ['Total', subtotal + frete]]) {
      const linha = elemento('div', '', titulo === 'Total' ? 'resumo-linha total' : 'resumo-linha');
      linha.append(elemento('span', titulo), elemento('span', moeda(valor)));
      resumo.push(linha);
    }
  }
  el('resumo').replaceChildren(...resumo);
  formulario.hidden = !linhas.length;
  if (controleAtivo && dialogo.open) {
    const proximo = [...el('itens').querySelectorAll('button')].find(no =>
      !no.disabled && no.getAttribute('aria-label') === controleAtivo);
    (proximo ?? el('fechar')).focus();
  }
}

el('busca').addEventListener('input', renderizarCatalogo);
el('abrir').addEventListener('click', () => dialogo.showModal());
el('fechar').addEventListener('click', () => dialogo.close());
formulario.addEventListener('input', () => { if (!enviando) protocolo = undefined; });
formulario.addEventListener('submit', async evento => {
  evento.preventDefault();
  if (enviando || !carrinho.size) return;
  const dados = Object.fromEntries(new FormData(formulario));
  const mensagem = el('mensagem');
  const botaoEnviar = formulario.querySelector('[type=submit]');
  protocolo ??= crypto.randomUUID();
  enviando = true;
  [...formulario.elements].forEach(campo => { campo.disabled = true; });
  botaoEnviar.textContent = 'Registrando…';
  delete mensagem.dataset.confirmacao;
  mensagem.textContent = '';
  try {
    const resposta = await fetch('/api/pedidos', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        ...dados, maior: dados.maior === 'on', protocolo,
        itens: [...carrinho].map(([id, quantidade]) => ({ id, quantidade }))
      })
    });
    const recibo = await resposta.json();
    if (!resposta.ok) {
      if (resposta.status === 409) {
        protocolo = undefined;
        await carregarCatalogo();
      }
      throw new Error(recibo.erro);
    }
    carrinho.clear();
    protocolo = undefined;
    formulario.reset();
    mensagem.dataset.confirmacao = 'sim';
    mensagem.textContent = 'Pedido #' + recibo.id + ' registrado. Total: ' + moeda(recibo.total) + '.';
    await carregarCatalogo();
  } catch (erro) {
    mensagem.textContent = erro instanceof TypeError ? 'Falha na conexão. Tente confirmar novamente.' : erro.message;
  } finally {
    enviando = false;
    [...formulario.elements].forEach(campo => { campo.disabled = false; });
    botaoEnviar.textContent = 'Confirmar pedido';
    renderizarSacola();
  }
});
carregarCatalogo();
