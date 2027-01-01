package main.java.library.interfaces;

import java.util.List;

import main.java.library.models.catalogs.Category;

public interface CategoryDao extends CrudService<Category> {
    List<Category> findByName(String name);
}
