package library.daos;

import java.util.List;

import library.interfaces.CrudService;
import library.models.catalogs.Book;

public class BookDao implements CrudService<Book> {

    @Override
    public Book findById(int id) {
        // TODO Auto-generated method stub
        return null;
    }

    @Override
    public List<Book> listAll() {
        // TODO Auto-generated method stub
        return null;
    }

    @Override
    public boolean create(Book entity) {
        // TODO Auto-generated method stub
        return false;
    }

    @Override
    public boolean update(Book entity) {
        // TODO Auto-generated method stub
        return false;
    }
    
    @Override
    public boolean delete(int id) {
        // TODO Auto-generated method stub
        return false;
    }
}
