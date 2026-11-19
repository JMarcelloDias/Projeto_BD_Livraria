package br.edu.ucsal.livraria.model;

import java.math.BigDecimal;
import java.util.Date;
import java.util.ArrayList;
import java.util.List;

import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

import br.edu.ucsal.livraria.model.enums.FormaPagamento;

@Entity 
@Table (name = "venda")
// essa classe é apenas uma entidade para consultas não vai ser persistida no banco de dados
// essa anotação @NamedQueries permite definir várias consultas nomeadas para a entidade Venda
@NamedQueries({ 
    @NamedQuery (
        name = "Venda.totalPorClienteComHaving",
        query = "SELECT c.nome, COUNT(DISTINCT v.id), "+
                "SUM((iv.quantidade * iv.precoUnitario) - iv.desconto) AS totalGasto " +
                "FROM Venda v " +
                "JOIN v.cliente c " +
                "JOIN v.itens iv " +
                "GROUP BY c.id, c.nome " +
                "HAVING SUM((iv.quantidade * iv.precoUnitario) - iv.desconto) >= :valorMinimo " +
                "ORDER BY totalGasto DESC"
    )
})
public class Venda {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "data_hora", nullable = false)
    private Date dataHora;

    //enum
    @Enumerated(EnumType.STRING)
    @Column(name = "forma_pagamento", nullable = false, length = 20)
    private FormaPagamento formaPagamento;

    // uma venda só pode ser de um cliente mas um cliente pode ter várias vendas
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    // uma venda só pode ser de uma loja mas uma loja pode ter várias vendas
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "loja_id", nullable = false)
    private Loja loja;

    // uma venda só pode ser de um funcionário mas um funcionário pode ter várias vendas
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "funcionario_id")
    private Funcionario funcionario;

    // uma venda pode ter vários itens mas um item só pode ser de uma venda
    @OneToMany(mappedBy = "venda", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<ItemVenda> itens = new ArrayList<>();

    public Venda() {
        this.dataHora = new Date();
    }

    public Venda(Date dataHora, FormaPagamento formaPagamento, Cliente cliente, Loja loja, Funcionario funcionario) {
        this.dataHora = dataHora != null ? dataHora : new Date();
        this.formaPagamento = formaPagamento;
        this.cliente = cliente;
        this.loja = loja;
        this.funcionario = funcionario;
    }

    public void adicionarItem(ItemVenda item) {
        item.setVenda(this);
        this.itens.add(item);
    }

    // calcula o valor líquido total da venda somando os subtotais de cada item
    public BigDecimal calcularValorLiquidoTotal() {
        BigDecimal total = BigDecimal.ZERO;
        for (ItemVenda item : itens) {
            total = total.add(item.calcularSubtotalLiquido());
        }
        return total;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Date getDataHora() { return dataHora; }
    public void setDataHora(Date dataHora) { this.dataHora = dataHora; }
    public FormaPagamento getFormaPagamento() { return formaPagamento; }
    public void setFormaPagamento(FormaPagamento formaPagamento) { this.formaPagamento = formaPagamento; }
    public Cliente getCliente() { return cliente; }
    public void setCliente(Cliente cliente) { this.cliente = cliente; }
    public Loja getLoja() { return loja; }
    public void setLoja(Loja loja) { this.loja = loja; }
    public Funcionario getFuncionario() { return funcionario; }
    public void setFuncionario(Funcionario funcionario) { this.funcionario = funcionario; }
    public List<ItemVenda> getItens() { return itens; }
    public void setItens(List<ItemVenda> itens) { this.itens = itens; }
    @Override
    public String toString() {
        return String.format("Venda ID: %d | Data: %tF %tT | Pagamento: %s",
                id, dataHora, dataHora, formaPagamento);
    }

}
