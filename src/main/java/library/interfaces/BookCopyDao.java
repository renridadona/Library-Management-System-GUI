package main.java.library.interfaces;

import java.util.List;

import main.java.library.models.catalogs.BookCopy;
import main.java.library.models.catalogs.CopyStatus;

public interface BookCopyDao extends CrudService<BookCopy> {
    List<BookCopy> listByBookId(int bookId);

    boolean updateIfNotOnLoan(BookCopy entity, CopyStatus expectedStatus);
}
