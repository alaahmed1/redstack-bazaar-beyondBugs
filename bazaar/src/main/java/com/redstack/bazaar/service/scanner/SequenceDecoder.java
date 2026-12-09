package com.redstack.bazaar.service.scanner;

import java.util.List;
public interface SequenceDecoder{
    List<Integer> decode(String barcode);
}
