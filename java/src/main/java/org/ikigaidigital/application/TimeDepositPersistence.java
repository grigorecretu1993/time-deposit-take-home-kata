package org.ikigaidigital.application;

import java.util.List;

public interface TimeDepositPersistence {

    List<TimeDepositView> findAll();

    List<TimeDepositBalance> findAllForUpdate();

    void updateBalances(List<TimeDepositBalance> deposits);
}
