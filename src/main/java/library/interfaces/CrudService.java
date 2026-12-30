package main.java.library.interfaces;

import java.util.List;

public interface CrudService<T> {
    public List<T> listAll(); 
    public T findById(int id);
    public boolean create(T entity);
    public boolean update(T entity);
    public boolean delete(int id);
}
