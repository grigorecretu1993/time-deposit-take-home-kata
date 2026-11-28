package org.ikigaidigital.application;

import java.util.List;
import java.math.BigDecimal;

public interface TimeDepositPersistence {

    List<TimeDepositView> findAll();

    List<TimeDepositBalance> findAllForUpdate();

    void updateBalance(int id, BigDecimal balance);
}
