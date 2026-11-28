package org.ikigaidigital.application;

import org.ikigaidigital.TimeDeposit;

import java.util.List;

public interface TimeDepositPersistence {

    List<TimeDepositView> findAll();

    List<TimeDeposit> findAllForUpdate();

    void updateBalances(List<TimeDeposit> deposits);
}
