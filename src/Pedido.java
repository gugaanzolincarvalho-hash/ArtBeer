import java.sql.*;
import java.util.*;

final class Pedido {
    static final int FRETE = 799;

    record Item(int id, int quantidade) {}
    record Dados(String protocolo, String nome, String telefone, String endereco,
                 String pagamento, boolean maior, List<Item> itens) {}
    record Recibo(long id, int total) {}

    static Recibo salvar(Connection db, Dados dados) throws SQLException {
        validar(dados);
        db.setAutoCommit(false);
        try (var pedido = db.prepareStatement("""
                INSERT OR IGNORE INTO pedidos
                (protocolo,nome,telefone,endereco,pagamento,subtotal,frete,total)
                VALUES (?,?,?,?,?,0,?,0)
                """)) {
            pedido.setString(1, dados.protocolo());
            pedido.setString(2, dados.nome().strip());
            pedido.setString(3, dados.telefone());
            pedido.setString(4, dados.endereco().strip());
            pedido.setString(5, dados.pagamento());
            pedido.setInt(6, FRETE);
            boolean novo = pedido.executeUpdate() == 1;
            Recibo recibo = localizar(db, dados.protocolo());
            if (!novo) {
                db.commit();
                return recibo;
            }
            int subtotal = 0;
            for (Item item : dados.itens()) {
                subtotal += item.quantidade() * baixarEstoque(db, recibo.id(), item);
            }
            int total = subtotal + FRETE;
            try (var update = db.prepareStatement("UPDATE pedidos SET subtotal=?,total=? WHERE id=?")) {
                update.setInt(1, subtotal);
                update.setInt(2, total);
                update.setLong(3, recibo.id());
                update.executeUpdate();
            }
            db.commit();
            return new Recibo(recibo.id(), total);
        } catch (SQLException | RuntimeException erro) {
            db.rollback();
            throw erro;
        }
    }

    private static Recibo localizar(Connection db, String protocolo) throws SQLException {
        try (var consulta = db.prepareStatement("SELECT id,total FROM pedidos WHERE protocolo=?")) {
            consulta.setString(1, protocolo);
            try (var resultado = consulta.executeQuery()) {
                if (!resultado.next()) throw new SQLException("Pedido não encontrado");
                return new Recibo(resultado.getLong(1), resultado.getInt(2));
            }
        }
    }

    private static int baixarEstoque(Connection db, long pedidoId, Item item) throws SQLException {
        int preco;
        try (var update = db.prepareStatement("""
                UPDATE produtos SET estoque=estoque-? WHERE id=? AND estoque>=? RETURNING preco
                """)) {
            update.setInt(1, item.quantidade());
            update.setInt(2, item.id());
            update.setInt(3, item.quantidade());
            try (var resultado = update.executeQuery()) {
                if (!resultado.next()) {
                    throw new IllegalStateException("Estoque insuficiente. Atualize a lista e ajuste o carrinho.");
                }
                preco = resultado.getInt(1);
            }
        }
        try (var inserir = db.prepareStatement("INSERT INTO itens_pedido VALUES (?,?,?,?)")) {
            inserir.setLong(1, pedidoId);
            inserir.setInt(2, item.id());
            inserir.setInt(3, item.quantidade());
            inserir.setInt(4, preco);
            inserir.executeUpdate();
        }
        return preco;
    }

    private static boolean textoValido(String texto, int minimo, int maximo) {
        return texto != null && texto.strip().length() >= minimo && texto.length() <= maximo;
    }

    private static void validar(Dados dados) {
        if (dados == null || !dados.maior() || !textoValido(dados.nome(), 2, 100)
                || !textoValido(dados.endereco(), 8, 350)
                || !textoValido(dados.telefone(), 8, 24)
                || !dados.telefone().matches("[0-9 ()+.-]+")
                || !dados.telefone().replaceAll("[^0-9]", "").matches("[0-9]{10,13}")
                || dados.pagamento() == null || !List.of("Pix", "Cartão", "Dinheiro").contains(dados.pagamento())
                || dados.protocolo() == null || !dados.protocolo().matches("[a-f0-9-]{36}")
                || dados.itens() == null || dados.itens().isEmpty() || dados.itens().size() > 50) {
            throw new IllegalArgumentException("Confira os dados de entrega e confirme que tem 18 anos ou mais.");
        }
        var ids = new HashSet<Integer>();
        for (Item item : dados.itens()) {
            if (item == null || item.id() < 1 || item.quantidade() < 1
                    || item.quantidade() > 99 || !ids.add(item.id())) {
                throw new IllegalArgumentException("Confira os itens e as quantidades do carrinho.");
            }
        }
    }
}
