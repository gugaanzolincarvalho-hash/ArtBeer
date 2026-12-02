CREATE TABLE IF NOT EXISTS produtos (
  id INTEGER PRIMARY KEY, nome TEXT NOT NULL, categoria TEXT NOT NULL,
  descricao TEXT NOT NULL, preco INTEGER NOT NULL CHECK(preco >= 0),
  estoque INTEGER NOT NULL CHECK(estoque >= 0)
);
CREATE TABLE IF NOT EXISTS pedidos (
  id INTEGER PRIMARY KEY, protocolo TEXT NOT NULL UNIQUE,
  nome TEXT NOT NULL, telefone TEXT NOT NULL, endereco TEXT NOT NULL,
  pagamento TEXT NOT NULL, subtotal INTEGER NOT NULL, frete INTEGER NOT NULL,
  total INTEGER NOT NULL, criado_em TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS itens_pedido (
  pedido_id INTEGER NOT NULL REFERENCES pedidos(id),
  produto_id INTEGER NOT NULL REFERENCES produtos(id),
  quantidade INTEGER NOT NULL CHECK(quantidade > 0),
  preco_unitario INTEGER NOT NULL, PRIMARY KEY(pedido_id, produto_id)
);
