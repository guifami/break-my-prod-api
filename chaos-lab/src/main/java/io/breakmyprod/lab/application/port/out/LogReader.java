package io.breakmyprod.lab.application.port.out;

import java.util.List;

public interface LogReader {

    List<String> recent();

    void clear();
}
