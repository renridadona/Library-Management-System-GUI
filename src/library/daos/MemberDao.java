package library.daos;

import java.util.List;

import library.interfaces.CrudService;
import library.models.users.Member;

public class MemberDao implements CrudService<Member> {

    @Override
    public boolean create(Member entity) {
        // TODO Auto-generated method stub
        return false;
    }

    @Override
    public boolean delete(int id) {
        // TODO Auto-generated method stub
        return false;
    }

    @Override
    public Member findById(int id) {
        // TODO Auto-generated method stub
        return null;
    }

    @Override
    public List<Member> listAll() {
        // TODO Auto-generated method stub
        return null;
    }

    @Override
    public boolean update(Member entity) {
        // TODO Auto-generated method stub
        return false;
    }
    
}
