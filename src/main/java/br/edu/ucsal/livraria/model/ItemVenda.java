package br.edu.ucsal.livraria.model;

import java.math.BigDecimal;
import javax.persistence.*;

@Entity
@Table(
    name = "item_venda",
    uniqueConstraints = @UniqueConstraint(name = "uq_item_venda_venda_livro", columnNames = {"venda_id", "livro_id"})
) // essa entidade representa um item de uma venda que é composto por um livro, a quantidade vendida, o preço unitário e o desconto aplicado
// o uniqueConstraints garante que não existam dois itens de venda com o mesmo livro na mesma venda
public class ItemVenda {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Integer quantidade;

    //o precision e scale definem a precisão e a escala do campo decimal no banco de dados garantindo que o valor seja armazenado corretamente
    @Column(name = "preco_unitario", nullable = false, precision = 10, scale = 2)
    private BigDecimal precoUnitario;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal desconto = BigDecimal.ZERO;

    // uma venda pode ter vários itens mas um item só pode ter uma venda
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "venda_id", nullable = false)
    private Venda venda;

    // uma venda pode ter vários itens mas um item só pode ter um livro
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "livro_id", nullable = false)
    private Livro livro;

    public ItemVenda() {}

    public ItemVenda(Livro livro, Integer quantidade, BigDecimal precoUnitario, BigDecimal desconto) {
        this.livro = livro;
        this.quantidade = quantidade;
        this.precoUnitario = precoUnitario;
        this.desconto = desconto != null ? desconto : BigDecimal.ZERO;
    }

    public BigDecimal calcularSubtotalLiquido() {
        BigDecimal bruto = precoUnitario.multiply(BigDecimal.valueOf(quantidade));
        return bruto.subtract(desconto != null ? desconto : BigDecimal.ZERO);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getQuantidade() { return quantidade; }
    public void setQuantidade(Integer quantidade) { this.quantidade = quantidade; }
    public BigDecimal getPrecoUnitario() { return precoUnitario; }
    public void setPrecoUnitario(BigDecimal precoUnitario) { this.precoUnitario = precoUnitario; }
    public BigDecimal getDesconto() { return desconto; }
    public void setDesconto(BigDecimal desconto) { this.desconto = desconto; }
    public Venda getVenda() { return venda; }
    public void setVenda(Venda venda) { this.venda = venda; }
    public Livro getLivro() { return livro; }
    public void setLivro(Livro livro) { this.livro = livro; }

    @Override
    public String toString() {
        return String.format("ItemID: %d | Qtd: %d | Preço Unit.: R$ %.2f | Desconto: R$ %.2f | Subtotal: R$ %.2f",
                id, quantidade, precoUnitario, desconto, calcularSubtotalLiquido());
    }
}