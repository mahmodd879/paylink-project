package com.paylink.paylink.biller;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class BillerAdapterRegistry {

  private final Map<BillerCode, BillerAdapter> adapters = new EnumMap<>(BillerCode.class);

  public BillerAdapterRegistry(List<BillerAdapter> adapterList) {
    for (BillerAdapter adapter : adapterList) {
      adapters.put(adapter.supportedBiller(), adapter);
    }
  }

  public BillerAdapter getAdapter(BillerCode billerCode) {
    BillerAdapter adapter = adapters.get(billerCode);
    if (adapter == null) {
      throw new IllegalArgumentException("No adapter registered for biller: " + billerCode);
    }
    return adapter;
  }
}
