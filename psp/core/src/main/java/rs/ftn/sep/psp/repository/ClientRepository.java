package rs.ftn.sep.psp.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import rs.ftn.sep.psp.model.Client;

public interface ClientRepository extends JpaRepository<Client, UUID> {

    List<Client> findAllByOrderByName();
}
