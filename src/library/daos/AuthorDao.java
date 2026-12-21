package library.daos;

import java.util.List;

import library.interfaces.CrudService;
import library.models.catalogs.Author;

public class AuthorDao implements CrudService<Author> {

    @Override
    public boolean create(Author entity) {
        // TODO Auto-generated method stub
        return false;
    }

    @Override
    public boolean delete(int id) {
        // TODO Auto-generated method stub
        return false;
    }

    @Override
    public Author findById(int id) {
        // TODO Auto-generated method stub
        return null;
    }

    @Override
    public List<Author> listAll() {
        // TODO Auto-generated method stub
        return null;
    }

    @Override
    public boolean update(Author entity) {
        // TODO Auto-generated method stub
        return false;
    }
    
}
