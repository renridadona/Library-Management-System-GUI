package library.daos;

import java.util.List;
import library.interfaces.CrudService;
import library.models.catalogs.BookCopy;

public class BookCopyDao implements CrudService<BookCopy> {

    @Override
    public boolean create(BookCopy entity) {
        // TODO Auto-generated method stub
        return false; 
    }

    @Override
    public boolean delete(int id) {
        // TODO Auto-generated method stub
        return false; 
    }

    @Override
    public BookCopy findById(int id) { 
        // TODO Auto-generated method stub
        return null;
    }

    @Override
    public List<BookCopy> listAll() {
        // TODO Auto-generated method stub
        return null;
    }

    @Override
    public boolean update(BookCopy entity) {
        // TODO Auto-generated method stub
        return false;
    }
    
}
