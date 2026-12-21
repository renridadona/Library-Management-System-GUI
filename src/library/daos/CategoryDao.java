package library.daos;

import java.util.List;

import library.interfaces.CrudService;
import library.models.catalogs.Category;

public class CategoryDao implements CrudService<Category>{

    @Override
    public Category findById(int id) {
        // TODO Auto-generated method stub
        return null;
    }

    @Override
    public List<Category> listAll() {
        // TODO Auto-generated method stub
        return null;
    }

    @Override
    public boolean create(Category entity) {
        // TODO Auto-generated method stub
        return false;
    }

    @Override
    public boolean update(Category entity) {
        // TODO Auto-generated method stub
        return false;
    }
    
    @Override
    public boolean delete(int id) {
        // TODO Auto-generated method stub
        return false;
    }
}
