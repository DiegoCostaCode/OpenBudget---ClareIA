package br.com.diegocosta.openbudget.common.interfaces;

public interface IBaseMapper<E, REQ, RES> {

    E toEntity(REQ dto);

    RES toDTO(E entity);
}
