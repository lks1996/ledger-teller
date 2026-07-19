package kr.ledger.teller.repo;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ledger.teller.domain.Topic;
import kr.ledger.teller.domain.TopicStatus;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TopicRepository extends JpaRepository<Topic, Long> {

    List<Topic> findByStatusInOrderByCreatedAtAsc(Collection<TopicStatus> statuses);

    List<Topic> findByStatusInOrderByUpdatedAtDesc(Collection<TopicStatus> statuses);

    /** mint 콜백 시 제목으로 진행 중 소재를 찾아 상태 연결 */
    Optional<Topic> findFirstByTitleAndStatusIn(String title, Collection<TopicStatus> statuses);
}
