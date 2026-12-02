package main.example.hisba_main.checkresult.repository;

import main.example.hisba_main.checkresult.entity.CheckResult;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface CheckResultRepository extends JpaRepository<CheckResult, UUID> {

    @Query("""
            select c from CheckResult c
            where (cast(:verdict as string) is null or c.verdict = :verdict)
              and (cast(:productId as uuid) is null or c.productId = :productId)
              and (cast(:siteCode as string) is null or c.siteCode = :siteCode)
            order by c.checkedAt desc, c.id desc""")
    List<CheckResult> search(@Param("verdict") String verdict,
                             @Param("productId") UUID productId,
                             @Param("siteCode") String siteCode,
                             Pageable pageable);
}
