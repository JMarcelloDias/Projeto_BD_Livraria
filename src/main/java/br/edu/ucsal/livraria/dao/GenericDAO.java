package br.edu.ucsal.livraria.dao;

import java.io.Serializable;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityTransaction;
import br.edu.ucsal.livraria.util.JPAUtil;

public class GenericDAO <T, ID extends Serializable> {

    private final Class<T> classeEntidade;

    public GenericDAO(Class<T> classeEntidade) {
        this.classeEntidade = classeEntidade;
    }

    // CREATE: Entidade passa do estado NEW para MANAGED
    public void salvar(T entidade) {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(entidade);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw new RuntimeException("Erro ao salvar: " + e.getMessage(), e);
        } finally {
            em.close(); // Entidade passa para o estado DETACHED
        }
    }

    // UPDATE: Reanexa uma entidade DETACHED de volta para MANAGED 
    public T atualizar(T entidade) {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            T entidadeAtualizada = em.merge(entidade);
            tx.commit();
            return entidadeAtualizada;
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw new RuntimeException("Erro ao atualizar: " + e.getMessage(), e);
        } finally {
            em.close();
        }
    }

    // DELETE: Busca a entidade MANAGED e a passa para o estado REMOVED
    public void remover(ID id) {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            T entidade = em.find(classeEntidade, id);
            if (entidade != null) {
                em.remove(entidade);
            }
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw new RuntimeException("Erro ao remover entidade: " + e.getMessage(), e);
        } finally {
            em.close();
        }
    }

    // READ (Por ID)
    public T buscarPorId(ID id) {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            return em.find(classeEntidade, id);
        } finally {
            em.close();
        }
    }

    // READ (via JPQL)
    public List<T> listarTodos() {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            String jpql = "SELECT e FROM " + classeEntidade.getSimpleName() + " e";
            return em.createQuery(jpql, classeEntidade).getResultList();
        } finally {
            em.close();
        }
    }
}
