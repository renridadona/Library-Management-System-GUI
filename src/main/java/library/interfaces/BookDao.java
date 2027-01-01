package main.java.library.interfaces;

import java.util.List;

import main.java.library.models.catalogs.Book;

public interface BookDao extends CrudService<Book> {
    List<Book> findByNameOrAuthor(String query);
}
