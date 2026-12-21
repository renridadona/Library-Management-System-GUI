package library.daos;

import java.util.List;

import library.interfaces.CrudService;
import library.models.users.User;

public class UserDao implements CrudService<User> {

    @Override
    public boolean create(User entity) {
        // TODO Auto-generated method stub
        return false;
    }

    @Override
    public boolean delete(int id) {
        // TODO Auto-generated method stub
        return false;
    }

    @Override
    public User findById(int id) {
        // TODO Auto-generated method stub
        return null;
    }

    @Override
    public List<User> listAll() {
        // TODO Auto-generated method stub
        return null;
    }

    @Override
    public boolean update(User entity) {
        // TODO Auto-generated method stub
        return false;
    }
    
}
