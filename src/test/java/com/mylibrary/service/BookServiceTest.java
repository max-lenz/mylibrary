package com.mylibrary.service;

import com.mylibrary.dto.book.BookDTO;
import com.mylibrary.dto.book.NewBookPayload;
import com.mylibrary.dto.book.UpdateBookPayload;
import com.mylibrary.entity.Book;
import com.mylibrary.entity.BookLoanStatus;
import com.mylibrary.exception.ResourceConflictExceptionLibrary;
import com.mylibrary.exception.ResourceNotFoundExceptionLibrary;
import com.mylibrary.metrics.LibraryMetrics;
import com.mylibrary.repository.BookLoanRepository;
import com.mylibrary.repository.BookRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookServiceTest {

    private static final String ISBN = "9780134685991";

    @Mock
    private BookRepository bookRepository;
    @Mock
    private BookLoanRepository bookLoanRepository;
    @Mock
    private LibraryMetrics metrics;

    @InjectMocks
    private BookService bookService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private Book book(Long id, int total, int available) {
        Book book = new Book("Clean Code", "Robert C. Martin", ISBN, 2008, total);
        book.setId(id);
        book.setAvailableCopies(available);
        return book;
    }

    // ---------- getBookById ----------

    @Test
    void getBookById_returnsBook_whenExists() {
        when(bookRepository.findById(1L)).thenReturn(Optional.of(book(1L, 3, 3)));

        BookDTO result = bookService.getBookById(1L);

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.title()).isEqualTo("Clean Code");
        assertThat(result.isbn()).isEqualTo(ISBN);
    }

    @Test
    void getBookById_throwsNotFound_whenMissing() {
        when(bookRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookService.getBookById(99L))
                .isInstanceOf(ResourceNotFoundExceptionLibrary.class);
    }

    // ---------- addNewBook ----------

    @Test
    void addNewBook_trimsInput_savesBook_andRecordsMetric() {
        NewBookPayload payload = new NewBookPayload(
                "  Clean Code ", " Robert C. Martin  ", " " + ISBN + " ", 2008, 3);
        when(bookRepository.existsByIsbn(ISBN)).thenReturn(false);
        when(bookRepository.save(any(Book.class))).thenAnswer(invocation -> {
            Book saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        BookDTO result = bookService.addNewBook(payload);

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.title()).isEqualTo("Clean Code");
        assertThat(result.author()).isEqualTo("Robert C. Martin");
        assertThat(result.isbn()).isEqualTo(ISBN);
        assertThat(result.availableCopies()).isEqualTo(3);
        verify(metrics).recordBookCreated();
    }

    @Test
    void addNewBook_throwsConflict_whenIsbnAlreadyExists() {
        NewBookPayload payload = new NewBookPayload("Clean Code", "Robert C. Martin", ISBN, 2008, 3);
        when(bookRepository.existsByIsbn(ISBN)).thenReturn(true);

        assertThatThrownBy(() -> bookService.addNewBook(payload))
                .isInstanceOf(ResourceConflictExceptionLibrary.class);

        verify(bookRepository, never()).save(any(Book.class));
        verify(metrics, never()).recordBookCreated();
    }

    // ---------- deleteBookById ----------

    @Test
    void deleteBookById_throwsConflict_whenActiveLoansExist() {
        Book book = book(1L, 3, 1);
        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));
        when(bookLoanRepository.countByBookIdAndLoanStatus(1L, BookLoanStatus.ACTIVE)).thenReturn(2L);

        assertThatThrownBy(() -> bookService.deleteBookById(1L))
                .isInstanceOf(ResourceConflictExceptionLibrary.class);

        verify(bookRepository, never()).delete(any(Book.class));
        verify(metrics, never()).recordBookDeleted();
    }

    @Test
    void deleteBookById_deletesBook_whenNoActiveLoans() {
        // the service reads the current user for the audit log
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken("admin", "n/a"));
        Book book = book(1L, 3, 3);
        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));
        when(bookLoanRepository.countByBookIdAndLoanStatus(1L, BookLoanStatus.ACTIVE)).thenReturn(0L);

        bookService.deleteBookById(1L);

        verify(bookRepository).delete(book);
        verify(metrics).recordBookDeleted();
    }

    // ---------- updateBookById ----------

    @Test
    void updateBookById_recalculatesAvailableCopies() {
        // 5 copies in total, 2 available => 3 are on loan
        Book book = book(1L, 5, 2);
        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));
        UpdateBookPayload update = new UpdateBookPayload(
                "Clean Code", "Robert C. Martin", ISBN, 2008, 10);

        BookDTO result = bookService.updateBookById(1L, update);

        assertThat(result.totalCopies()).isEqualTo(10);
        assertThat(result.availableCopies()).isEqualTo(7);
    }

    @Test
    void updateBookById_throwsConflict_whenTotalCopiesLessThanLoaned() {
        // 3 copies are on loan, new total of 2 is impossible
        Book book = book(1L, 5, 2);
        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));
        UpdateBookPayload update = new UpdateBookPayload(
                "Clean Code", "Robert C. Martin", ISBN, 2008, 2);

        assertThatThrownBy(() -> bookService.updateBookById(1L, update))
                .isInstanceOf(ResourceConflictExceptionLibrary.class);
    }
}