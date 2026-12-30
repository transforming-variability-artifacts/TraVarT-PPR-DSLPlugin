Attribute "partialProduct": { description: "Part of a product", defaultValue: "false", type: "String" }
Attribute "deltaFile": { description: "File", defaultValue: "", type: "String" }
Product "Engine": { name: "Engine", isAbstract: true, partialProduct: "true" }
Product "Gas": { name: "Gas", partialProduct: "true", implements: [ "Engine" ] }
Product "Electric": { name: "Electric", partialProduct: "true", implements: [ "Engine" ], excludes: [ "Gas" ] }
Product "Radio": { name: "Radio", partialProduct: "true", requires: [ "Electric" ] }
Product "Kit": { name: "Kit", partialProduct: "true", implements: [ "Engine", "Radio" ] }
Product "Car": { name: "Car", isAbstract: true, requires: [ "Engine" ] }
Resource "Robot": { name: "Robot", isAbstract: true }
Resource "RobotA": { name: "RobotA", implements: [ "Robot" ] }
Resource "RobotB": { name: "RobotB", implements: [ "Robot" ], excludes: [ "RobotA" ], requires: [ "Press" ] }
Resource "Press": { name: "Press" }
Process "Mount": { name: "Mount", isAbstract: true }
Process "MountGas": { name: "MountGas", implements: [ "Mount" ], inputs: [ { productId: "Gas" } ], resources: [ { resourceId: "RobotA" } ] }
Process "MountElectric": { name: "MountElectric", implements: [ "Mount" ], excludes: [ "MountGas" ], inputs: [ { productId: "Electric" }, { productId: "Radio" } ], requires: [ "Mount" ] }
Process "Paint": { name: "Paint", requires: [ "MountElectric" ] }
Constraint "C1": { definition: "Gas, Radio -> Gas implies not Radio" }
