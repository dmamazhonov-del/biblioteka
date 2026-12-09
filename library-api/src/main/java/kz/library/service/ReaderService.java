package kz.library.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import kz.library.dto.ReaderRequest;
import kz.library.dto.ReaderResponse;
import kz.library.entity.Reader;
import kz.library.exception.ConflictException;
import kz.library.exception.NotFoundException;
import kz.library.repository.LoanRepository;
import kz.library.repository.ReaderRepository;

@Service
public class ReaderService {

    private final ReaderRepository readerRepository;
    private final LoanRepository loanRepository;

    public ReaderService(ReaderRepository readerRepository, LoanRepository loanRepository) {
        this.readerRepository = readerRepository;
        this.loanRepository = loanRepository;
    }

    @Transactional
    public ReaderResponse create(ReaderRequest request) {
        if (readerRepository.existsByEmail(request.email())) {                   // правило 7
            throw new ConflictException("Читатель с email " + request.email() + " уже существует");
        }
        Reader reader = new Reader();
        reader.setFullName(request.fullName());
        reader.setEmail(request.email());
        reader.setPhone(request.phone());
        return ReaderResponse.from(readerRepository.save(reader));
    }

    @Transactional(readOnly = true)
    public List<ReaderResponse> findAll() {
        return readerRepository.findAll().stream().map(ReaderResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ReaderResponse findById(Long id) {
        return ReaderResponse.from(getEntity(id));
    }

    @Transactional
    public ReaderResponse update(Long id, ReaderRequest request) {
        Reader reader = getEntity(id);
        if (readerRepository.existsByEmailAndIdNot(request.email(), id)) {       // правило 7
            throw new ConflictException("Читатель с email " + request.email() + " уже существует");
        }
        reader.setFullName(request.fullName());
        reader.setEmail(request.email());
        reader.setPhone(request.phone());
        return ReaderResponse.from(reader);
    }

    @Transactional
    public void delete(Long id) {
        Reader reader = getEntity(id);
        if (loanRepository.existsByReaderIdAndReturnDateIsNull(id)) {            // правило 8
            throw new ConflictException("Нельзя удалить читателя с id=" + id + ": есть невозвращённые книги");
        }
        loanRepository.deleteByReaderId(id);                                     // только закрытая история выдач
        readerRepository.delete(reader);
    }

    private Reader getEntity(Long id) {
        return readerRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Читатель с id=" + id + " не найден"));
    }
}
