package com.example.rentrella.device.entity;

/** CLOSE는 예전 자동 닫힘 기능이 DB에 남긴 명령을 읽기 위해서만 남겨 둔다. 새로 만들지 않는다. */
public enum CommandType { RENT, RETURN, OPEN, CLOSE }
