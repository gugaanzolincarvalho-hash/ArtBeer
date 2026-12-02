# ArtBeer Delivery

Projeto Java com interface em HTML, CSS e JavaScript e banco SQLite. O catálogo de demonstração inclui cervejas, combos, bebidas sem álcool e gelo.

## Rodar no VS Code

Instale o JDK 21, com `java`, `javac` e `jar` no PATH. A primeira compilação usa o `curl` para baixar duas dependências do Maven Central. Extraia o ZIP e abra a pasta `ArtBeer` no VS Code.

- No Windows, execute `.\compilar.bat` e depois `.\iniciar.bat` no terminal.
- No Linux ou macOS, execute `sh compilar.sh` e depois `sh iniciar.sh`.
- Você também pode usar **Terminal → Executar Tarefa → ArtBeer: iniciar**.

Abra http://localhost:3000. Para encerrar o servidor, pressione Ctrl+C no terminal.

## Arquivos principais

- `src/ArtBeer.java` serve a interface e a API.
- `src/Pedido.java` valida o pedido, registra itens e atualiza estoque em uma transação.
- `web/` contém a interface e a lógica da sacola.
- `banco/esquema.sql` cria as tabelas de produtos, pedidos e itens.
- `banco/catalogo.sql` contém o catálogo inicial.
- `MANIFEST.MF` configura o executável `GestaoVendas.jar`, gerado na compilação.

## Banco e configuração

O servidor cria `dados/artbeer.sqlite` na primeira execução e conserva os dados entre reinícios. Os preços e o frete são armazenados em centavos. Os pedidos podem ser consultados em um visualizador SQLite ou pela linha de comando, se o cliente SQLite estiver instalado.

```sql
SELECT id, criado_em, pagamento, total / 100.0 AS total_reais
FROM pedidos ORDER BY id DESC;
```

Para mudar a porta ou o local do banco, copie `conexao.exemplo.properties` para `conexao.properties` e edite a cópia. O frete de exemplo está em `src/Pedido.java`. A opção de pagamento é registrada para cobrança na entrega.
