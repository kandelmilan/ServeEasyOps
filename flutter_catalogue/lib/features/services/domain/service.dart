class Service {
  const Service({
    required this.id,
    required this.name,
    required this.description,
    required this.price,
    required this.active,
  });

  final String id;
  final String name;
  final String description;
  final double price;
  final bool active;
}

class ServicePage {
  const ServicePage({
    required this.items,
    required this.page,
    required this.totalPages,
  });

  final List<Service> items;
  final int page;
  final int totalPages;
}
