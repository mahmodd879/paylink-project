package com.paylink.paylink.biller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BillerAdapterRegistry {

  private final Map<String, BillerAdapter> adapters = new HashMap<>();

  public BillerAdapterRegistry(List<BillerAdapter> adapterList) {
    for (BillerAdapter adapter : adapterList) {
      adapters.put(adapter.billerCode(), adapter);
    }
  }

  public BillerAdapter getAdapter(String billerCode) {
    BillerAdapter adapter = adapters.get(billerCode);
    if (adapter == null) {
      throw new IllegalArgumentException("No adapter registered for biller: " + billerCode);
    }
    return adapter;
  }
}
