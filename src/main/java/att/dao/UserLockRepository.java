package att.dao;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

import att.model.UserLock;
import att.model.UserLockKey;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;

@Repository
public interface UserLockRepository extends JpaRepository<UserLock, UserLockKey> {

    String LOCK_WAIT_TIMEOUT_SECONDS = "5";

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "org.hibernate.timeout", value = LOCK_WAIT_TIMEOUT_SECONDS))
    @Query("SELECT l FROM UserLock l WHERE l.userLockKey = :key")
    Optional<UserLock> findAndLock(@Param("key") UserLockKey key);
}
